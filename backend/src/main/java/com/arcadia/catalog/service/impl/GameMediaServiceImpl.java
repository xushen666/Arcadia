package com.arcadia.catalog.service.impl;
import com.arcadia.catalog.cache.CatalogCache;
import com.arcadia.catalog.dto.UpdateMediaOrderDTO;
import com.arcadia.catalog.entity.*;
import com.arcadia.catalog.enums.*;
import com.arcadia.catalog.mapper.*;
import com.arcadia.catalog.service.*;
import com.arcadia.catalog.vo.MediaVO;
import com.arcadia.common.exception.*;
import com.arcadia.common.web.ApiParamSupport;
import com.arcadia.infrastructure.storage.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
// AI 辅助生成（S4.2）：OSS 网络调用在商品锁外；登记、替换和排序使用商品行锁。
@Service
public class GameMediaServiceImpl implements GameMediaService {
    private final GameMapper games;private final GameMediaMapper media;private final GamePriceService price;
    private final ImageValidator images;private final FileStorageService storage;private final ObjectCleanup cleanup;
    private final CatalogCache cache;private final TransactionTemplate tx;
    public GameMediaServiceImpl(GameMapper games,GameMediaMapper media,GamePriceService price,ImageValidator images,
            FileStorageService storage,ObjectCleanup cleanup,CatalogCache cache,TransactionTemplate tx){
        this.games=games;this.media=media;this.price=price;this.images=images;this.storage=storage;this.cleanup=cleanup;this.cache=cache;this.tx=tx;
    }
    private Game mutable(Game g){if(g==null)throw error(ErrorCode.GAME_NOT_FOUND);if(g.getStatus()==GameStatus.ARCHIVED.code())throw error(ErrorCode.GAME_STATE_CONFLICT);return g;}
    private GameMedia require(long gameId,long mediaId){GameMedia m=media.selectById(mediaId);if(m==null||m.getGameId()!=gameId)throw error(ErrorCode.MEDIA_NOT_FOUND);return m;}
    private MediaVO view(GameMedia m){return new MediaVO(m.getId().toString(),MediaType.fromCode(m.getMediaType()),storage.resolveUrl(m.getObjectKey()),m.getSortOrder(),ApiParamSupport.toInstant(m.getCreatedAt()));}
    private void touch(long gameId){games.update(null,new LambdaUpdateWrapper<Game>().eq(Game::getId,gameId).set(Game::getUpdatedAt,now()));cache.invalidateAfterCommit(gameId);}
    private String upload(long gameId,MediaType type,MultipartFile file){
        var image=images.validateGameMedia(file);
        String key=storage.generateGameMediaKey(gameId,type.name().toLowerCase(Locale.ROOT),image.extension());
        storage.upload(key,image.bytes(),image.contentType());return key;
    }
    // AI 辅助修订（S4.7）：提交阶段报错后也可能执行回滚，只有提交前失败且确认回滚时才立即补偿。
    private <T> T registerUpload(String key, String context, TransactionCallback<T> register) {
        AtomicBoolean rolledBack = new AtomicBoolean();
        try {
            return tx.execute(status -> {
                try {
                    return register.doInTransaction(status);
                } catch (RuntimeException failure) {
                    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int completionStatus) {
                            rolledBack.set(completionStatus == STATUS_ROLLED_BACK);
                        }
                    });
                    throw failure;
                }
            });
        } catch (RuntimeException failure) {
            cleanup.compensateFailedUpload(key, !rolledBack.get(), context);
            throw failure;
        }
    }
    @Override public MediaVO create(long gameId,MediaType type,int sortOrder,MultipartFile file){
        if(type==null||sortOrder<0||(type!=MediaType.SCREENSHOT&&sortOrder!=0))throw error(ErrorCode.INVALID_PARAMETER);
        mutable(games.selectById(gameId));
        String key=upload(gameId,type,file);
        return registerUpload(key,"MEDIA_CREATE",s->{
            mutable(price.lockGame(gameId));
            if(media.selectCount(new LambdaQueryWrapper<GameMedia>().eq(GameMedia::getGameId,gameId).eq(GameMedia::getMediaType,type.code()).eq(GameMedia::getSortOrder,sortOrder))>0)
                throw error(ErrorCode.MEDIA_POSITION_CONFLICT);
            GameMedia m=new GameMedia();m.setGameId(gameId);m.setMediaType(type.code());m.setObjectKey(key);m.setSortOrder(sortOrder);m.setCreatedAt(now());
            try{media.insert(m);}catch(DuplicateKeyException e){throw error(ErrorCode.MEDIA_POSITION_CONFLICT);}
            MediaVO result=view(m);if(result.url()==null)throw error(ErrorCode.STORAGE_UNAVAILABLE);
            touch(gameId);return result;
        });
    }
    private record Replaced(MediaVO media,String previousKey){}
    @Override public MediaVO replace(long gameId,long mediaId,MultipartFile file){
        mutable(games.selectById(gameId));GameMedia observed=require(gameId,mediaId);
        String key=upload(gameId,MediaType.fromCode(observed.getMediaType()),file);
        Replaced result=registerUpload(key,"MEDIA_REPLACE",s->{
            mutable(price.lockGame(gameId));GameMedia m=require(gameId,mediaId);String old=m.getObjectKey();
            m.setObjectKey(key);media.updateById(m);MediaVO vo=view(m);
            if(vo.url()==null)throw error(ErrorCode.STORAGE_UNAVAILABLE);
            touch(gameId);return new Replaced(vo,old);
        });
        cleanup.cleanupReplacedOrRemovedKey(result.previousKey(),"MEDIA_REPLACED");
        return result.media();
    }
    @Override @Transactional public List<MediaVO> reorder(long gameId,UpdateMediaOrderDTO dto){
        mutable(price.lockGame(gameId));
        if(dto.mediaIds()==null)throw error(ErrorCode.INVALID_PARAMETER);
        List<Long> requested=new ArrayList<>();Set<Long> unique=new HashSet<>();
        for(String raw:dto.mediaIds()){
            long id=ApiParamSupport.parseId(raw,"mediaIds");if(!unique.add(id))throw error(ErrorCode.MEDIA_SET_CHANGED);requested.add(id);
        }
        List<GameMedia> current=media.selectList(new LambdaQueryWrapper<GameMedia>().eq(GameMedia::getGameId,gameId)
            .eq(GameMedia::getMediaType,MediaType.SCREENSHOT.code()).orderByAsc(GameMedia::getId).last("FOR UPDATE"));
        Map<Long,GameMedia> byId=new HashMap<>();Set<Integer> occupied=new HashSet<>();
        for(GameMedia m:current){byId.put(m.getId(),m);occupied.add(m.getSortOrder());}
        if(!byId.keySet().equals(unique))throw error(ErrorCode.MEDIA_SET_CHANGED);
        // 第一遍移到不与旧位置或最终 0..n-1 冲突的空位，再写最终序号。
        long temporary=requested.size();
        try{
            for(long id:requested){
                while(temporary<=Integer.MAX_VALUE&&occupied.contains((int)temporary))temporary++;
                if(temporary>Integer.MAX_VALUE)throw error(ErrorCode.MEDIA_POSITION_CONFLICT);
                media.update(null,new LambdaUpdateWrapper<GameMedia>().eq(GameMedia::getId,id).set(GameMedia::getSortOrder,(int)temporary));
                occupied.add((int)temporary++);
            }
            List<MediaVO> result=new ArrayList<>();
            for(int i=0;i<requested.size();i++){
                GameMedia m=byId.get(requested.get(i));m.setSortOrder(i);
                media.update(null,new LambdaUpdateWrapper<GameMedia>().eq(GameMedia::getId,m.getId()).set(GameMedia::getSortOrder,i));
                result.add(view(m));
            }
            touch(gameId);return result;
        }catch(DuplicateKeyException e){throw error(ErrorCode.MEDIA_POSITION_CONFLICT);}
    }
    @Override public void delete(long gameId,long mediaId){
        String removed=tx.execute(s->{
            Game game=mutable(price.lockGame(gameId));GameMedia m=require(gameId,mediaId);
            if(game.getStatus()==GameStatus.ON_SALE.code()&&m.getMediaType()==MediaType.COVER.code())throw error(ErrorCode.REQUIRED_MEDIA_MISSING);
            media.deleteById(mediaId);touch(gameId);return m.getObjectKey();
        });
        cleanup.cleanupReplacedOrRemovedKey(removed,"MEDIA_DELETED");
    }
}
