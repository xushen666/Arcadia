package com.arcadia.catalog.service.impl;
import com.arcadia.catalog.cache.CatalogCache;
import com.arcadia.catalog.dto.*;
import com.arcadia.catalog.entity.*;
import com.arcadia.catalog.enums.*;
import com.arcadia.catalog.mapper.*;
import com.arcadia.catalog.service.*;
import com.arcadia.catalog.vo.*;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.common.result.PageResult;
import com.arcadia.common.web.ApiParamSupport;
import com.arcadia.infrastructure.redis.RedisKey;
import com.arcadia.infrastructure.storage.FileStorageService;
import com.arcadia.operation.service.ActivityLogService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.TransactionException;
import org.springframework.dao.DataAccessException;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
// AI 辅助生成（S4.2）：公开缓存不含用户状态，VIEW 在每次成功详情中登记。
@Service
public class GameQueryServiceImpl implements GameQueryService {
    private final GameMapper games; private final GameQueryMapper query; private final GameTermMapper terms;
    private final GameMediaMapper media; private final GamePriceService price; private final TaxonomyService taxonomy;
    private final FileStorageService storage; private final CatalogCache cache; private final ActivityLogService logs;
    private final TransactionTemplate tx;
    public GameQueryServiceImpl(GameMapper games,GameQueryMapper query,GameTermMapper terms,GameMediaMapper media,
            GamePriceService price,TaxonomyService taxonomy,FileStorageService storage,CatalogCache cache,ActivityLogService logs,TransactionTemplate tx){
        this.games=games;this.query=query;this.terms=terms;this.media=media;this.price=price;this.taxonomy=taxonomy;this.storage=storage;this.cache=cache;this.logs=logs;this.tx=tx;
    }
    private record Projection(Game game,List<TermVO> categories,List<TermVO> tags,List<MediaVO> media,Promotion promotion,BigDecimal current,int discount) {
        String url(MediaType type){return media.stream().filter(m->m.mediaType()==type).map(MediaVO::url).filter(Objects::nonNull).findFirst().orElse(null);}
    }
    private Projection project(Game g,LocalDateTime now){
        var t=terms.terms(g.getId()).stream().map(x->new TermVO(x.getId().toString(),x.getName(),TermType.fromCode(x.getType()),x.getSortOrder())).toList();
        var m=media.selectList(new LambdaQueryWrapper<GameMedia>().eq(GameMedia::getGameId,g.getId())
            .orderByAsc(GameMedia::getMediaType,GameMedia::getSortOrder,GameMedia::getId)).stream().map(this::mediaView).toList();
        Promotion p=price.active(g,now);BigDecimal current=price.current(g,p);
        return new Projection(g,t.stream().filter(x->x.type()==TermType.CATEGORY).toList(),
            t.stream().filter(x->x.type()==TermType.TAG).toList(),m,p,current,price.discount(g.getOriginalPrice(),current));
    }
    private MediaVO mediaView(GameMedia m){return new MediaVO(m.getId().toString(),MediaType.fromCode(m.getMediaType()),storage.resolveUrl(m.getObjectKey()),m.getSortOrder(),ApiParamSupport.toInstant(m.getCreatedAt()));}
    private PromotionViewVO promotion(Promotion p){return p==null?null:new PromotionViewVO(p.getId().toString(),p.getName(),money(p.getSalePrice()),ApiParamSupport.toInstant(p.getStartAt()),ApiParamSupport.toInstant(p.getEndAt()));}
    private Game require(long id){Game g=games.selectById(id);if(g==null)throw error(ErrorCode.GAME_NOT_FOUND);return g;}
    private GameCardVO card(Projection p){Game g=p.game();return new GameCardVO(g.getId().toString(),g.getName(),p.url(MediaType.COVER),money(g.getOriginalPrice()),money(p.current()),p.discount(),p.categories(),p.tags(),g.getReleaseDate());}
    private AdminGameCardVO adminCard(Projection p){Game g=p.game();return new AdminGameCardVO(g.getId().toString(),g.getName(),p.url(MediaType.COVER),money(g.getOriginalPrice()),money(p.current()),GameStatus.fromCode(g.getStatus()),g.getFeaturedSort(),p.categories(),p.tags(),g.getReleaseDate(),ApiParamSupport.toInstant(g.getCreatedAt()),ApiParamSupport.toInstant(g.getUpdatedAt()));}
    private GameDetailVO detailView(Projection p){Game g=p.game();return new GameDetailVO(g.getId().toString(),g.getName(),p.url(MediaType.COVER),money(g.getOriginalPrice()),money(p.current()),p.discount(),p.categories(),p.tags(),g.getReleaseDate(),g.getShortDescription(),g.getDescription(),g.getDeveloper(),g.getPublisher(),g.getPlatforms(),g.getLanguages(),g.getMinimumRequirements(),g.getRecommendedRequirements(),p.url(MediaType.HERO),p.media().stream().filter(m->m.mediaType()==MediaType.SCREENSHOT).toList(),promotion(p.promotion()));}
    private AdminGameDetailVO adminDetailView(Projection p){Game g=p.game();return new AdminGameDetailVO(g.getId().toString(),g.getName(),p.url(MediaType.COVER),money(g.getOriginalPrice()),money(p.current()),GameStatus.fromCode(g.getStatus()),g.getFeaturedSort(),p.categories(),p.tags(),g.getReleaseDate(),ApiParamSupport.toInstant(g.getCreatedAt()),ApiParamSupport.toInstant(g.getUpdatedAt()),g.getShortDescription(),g.getDescription(),g.getDeveloper(),g.getPublisher(),g.getPlatforms(),g.getLanguages(),g.getMinimumRequirements(),g.getRecommendedRequirements(),p.media(),promotion(p.promotion()));}
    @Override @Transactional(readOnly=true) public HomeResultVO home(){
        LocalDateTime n=now();String key=RedisKey.homeCache();var cached=cache.get(key,HomeResultVO.class);
        if(cached.value()!=null)return cached.value();
        Map<Long,GameCardVO> projections=new HashMap<>();
        java.util.function.Function<String,List<GameCardVO>> section=s->query.home(s,n).stream().map(g->projections.computeIfAbsent(g.getId(),id->card(project(g,n)))).toList();
        HomeResultVO result=new HomeResultVO(section.apply("featured"),section.apply("popular"),section.apply("discounted"),section.apply("newReleases"));
        cache.put(key,cached.revision(),result,n,price.nextBoundary(null,n),CatalogCache.HOME_TTL);return result;
    }
    @Override @Transactional(readOnly=true) public PageResult<GameCardVO> list(GameQueryDTO q){
        taxonomy.validateTerms(q.categoryIds(),q.tagIds(),false);LocalDateTime n=now();
        var p=query.page(new Page<Game>(q.page(),q.pageSize()),GameStatus.ON_SALE.code(),ApiParamSupport.escapeLike(q.keyword()),q.categoryIds(),q.tagIds(),q.minPrice(),q.maxPrice(),q.discountOnly(),q.freeOnly(),q.sortBy(),n);
        return new PageResult<>(p.getRecords().stream().map(g->card(project(g,n))).toList(),p.getTotal(),q.page(),q.pageSize(),p.getPages());
    }
    @Override public GameDetailVO detail(long id,Long viewerId){
        try {
            return tx.execute(status -> {
                LocalDateTime n=now();String key=RedisKey.gameDetailCache(id);var cached=cache.get(key,GameDetailVO.class);
                Game g=require(id);if(g.getStatus()!=GameStatus.ON_SALE.code())throw error(ErrorCode.GAME_NOT_FOUND);
                GameDetailVO result=cached.value();
                if(result==null){result=detailView(project(g,n));cache.put(key,cached.revision(),result,n,price.nextBoundary(id,n),CatalogCache.DETAIL_TTL);}
                logs.recordView(viewerId,id);return result;
            });
        } catch(DataAccessException | TransactionException e) {
            org.slf4j.LoggerFactory.getLogger(GameQueryServiceImpl.class).warn("Catalog VIEW transaction failed gameId={} type={}",id,e.getClass().getSimpleName());
            throw error(ErrorCode.SERVICE_UNAVAILABLE);
        }
    }
    @Override @Transactional(readOnly=true) public PageResult<AdminGameCardVO> adminList(AdminGameQueryDTO q){
        taxonomy.validateTerms(q.categoryIds(),q.tagIds(),false);LocalDateTime n=now();
        var p=query.page(new Page<Game>(q.page(),q.pageSize()),q.status()==null?null:q.status().code(),ApiParamSupport.escapeLike(q.keyword()),q.categoryIds(),q.tagIds(),null,null,false,false,"PRICE".equals(q.sortBy())?"ORIGINAL_PRICE":q.sortBy(),n);
        return new PageResult<>(p.getRecords().stream().map(g->adminCard(project(g,n))).toList(),p.getTotal(),q.page(),q.pageSize(),p.getPages());
    }
    @Override @Transactional(readOnly=true) public AdminGameDetailVO adminDetail(long id){return adminDetailView(project(require(id),now()));}
    @Override @Transactional(readOnly=true) public RelatedGameVO related(long id){Projection p=project(require(id),now());Game g=p.game();return new RelatedGameVO(g.getId().toString(),g.getName(),p.url(MediaType.COVER),GameStatus.fromCode(g.getStatus()),money(g.getOriginalPrice()),money(p.current()),p.discount());}
    @Override public void invalidate(long id){cache.invalidateAfterCommit(id);}
}
