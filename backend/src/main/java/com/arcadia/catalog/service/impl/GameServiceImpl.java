package com.arcadia.catalog.service.impl;
import com.arcadia.catalog.cache.CatalogCache;
import com.arcadia.catalog.dto.*;
import com.arcadia.catalog.entity.*;
import com.arcadia.catalog.enums.*;
import com.arcadia.catalog.mapper.*;
import com.arcadia.catalog.service.*;
import com.arcadia.catalog.vo.AdminGameDetailVO;
import com.arcadia.common.exception.*;
import com.arcadia.common.web.ApiParamSupport;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
// AI 辅助生成（S4.2）：商品状态机、锁定写入、分类关系及原价约束。
@Service
public class GameServiceImpl implements GameService {
    private final GameMapper games;private final GameMediaMapper media;private final GameTermMapper links;
    private final GamePriceService price;private final GameQueryService query;private final TaxonomyService taxonomy;private final CatalogCache cache;
    public GameServiceImpl(GameMapper games,GameMediaMapper media,GameTermMapper links,GamePriceService price,GameQueryService query,TaxonomyService taxonomy,CatalogCache cache){
        this.games=games;this.media=media;this.links=links;this.price=price;this.query=query;this.taxonomy=taxonomy;this.cache=cache;
    }
    private void mutable(Game g){if(g.getStatus()==GameStatus.ARCHIVED.code())throw error(ErrorCode.GAME_STATE_CONFLICT);}
    private void saleReady(Game g){
        if(g.getName()==null||g.getName().isBlank()||g.getOriginalPrice()==null||g.getOriginalPrice().signum()<0||g.getShortDescription()==null||g.getShortDescription().isBlank())
            throw error(ErrorCode.GAME_INFORMATION_INCOMPLETE);
        if(media.selectCount(new LambdaQueryWrapper<GameMedia>().eq(GameMedia::getGameId,g.getId()).eq(GameMedia::getMediaType,MediaType.COVER.code()))==0)
            throw error(ErrorCode.REQUIRED_MEDIA_MISSING);
    }
    private AdminGameDetailVO changed(long id){cache.invalidateAfterCommit(id);return query.adminDetail(id);}
    @Override @Transactional public AdminGameDetailVO create(CreateGameDTO dto){
        Game g=new Game();
        g.setName(text(dto.getName(),"name",200,800,true));
        g.setOriginalPrice(money(dto.getOriginalPrice(),"originalPrice"));
        g.setShortDescription(text(dto.getShortDescription(),"shortDescription",500,2000,false));
        g.setDescription(text(dto.getDescription(),"description",20000,60000,false));
        g.setDeveloper(text(dto.getDeveloper(),"developer",150,600,false));
        g.setPublisher(text(dto.getPublisher(),"publisher",150,600,false));
        g.setReleaseDate(date(dto.getReleaseDate(),"releaseDate"));
        g.setPlatforms(text(dto.getPlatforms(),"platforms",200,800,false));
        g.setLanguages(text(dto.getLanguages(),"languages",500,2000,false));
        g.setMinimumRequirements(text(dto.getMinimumRequirements(),"minimumRequirements",10000,60000,false));
        g.setRecommendedRequirements(text(dto.getRecommendedRequirements(),"recommendedRequirements",10000,60000,false));
        g.setFeaturedSort(featured(dto.getFeaturedSort()));
        g.setStatus(GameStatus.DRAFT.code());g.setCreatedAt(now());g.setUpdatedAt(g.getCreatedAt());games.insert(g);
        return changed(g.getId());
    }
    @Override @Transactional public AdminGameDetailVO update(long id,UpdateGameDTO dto){
        Game g=price.lockGame(id);mutable(g);if(dto.empty())throw error(ErrorCode.INVALID_PARAMETER);
        if(dto.has("name"))g.setName(text(dto.getName(),"name",200,800,true));
        if(dto.has("originalPrice"))g.setOriginalPrice(money(dto.getOriginalPrice(),"originalPrice"));
        if(dto.has("shortDescription"))g.setShortDescription(text(dto.getShortDescription(),"shortDescription",500,2000,false));
        if(dto.has("description"))g.setDescription(text(dto.getDescription(),"description",20000,60000,false));
        if(dto.has("developer"))g.setDeveloper(text(dto.getDeveloper(),"developer",150,600,false));
        if(dto.has("publisher"))g.setPublisher(text(dto.getPublisher(),"publisher",150,600,false));
        if(dto.has("releaseDate"))g.setReleaseDate(date(dto.getReleaseDate(),"releaseDate"));
        if(dto.has("platforms"))g.setPlatforms(text(dto.getPlatforms(),"platforms",200,800,false));
        if(dto.has("languages"))g.setLanguages(text(dto.getLanguages(),"languages",500,2000,false));
        if(dto.has("minimumRequirements"))g.setMinimumRequirements(text(dto.getMinimumRequirements(),"minimumRequirements",10000,60000,false));
        if(dto.has("recommendedRequirements"))g.setRecommendedRequirements(text(dto.getRecommendedRequirements(),"recommendedRequirements",10000,60000,false));
        if(dto.has("featuredSort"))g.setFeaturedSort(featured(dto.getFeaturedSort()));
        if(dto.has("originalPrice"))price.validateOriginalPrice(id,g.getOriginalPrice(),now());
        if(g.getStatus()==GameStatus.ON_SALE.code())saleReady(g);
        g.setUpdatedAt(now());
        // 显式 set 允许 PATCH 将可空字段置 null；不使用 ORM 默认忽略 null 的更新策略。
        games.update(null,new LambdaUpdateWrapper<Game>().eq(Game::getId,id)
            .set(Game::getName,g.getName())
            .set(Game::getOriginalPrice,g.getOriginalPrice())
            .set(Game::getShortDescription,g.getShortDescription())
            .set(Game::getDescription,g.getDescription())
            .set(Game::getDeveloper,g.getDeveloper())
            .set(Game::getPublisher,g.getPublisher())
            .set(Game::getReleaseDate,g.getReleaseDate())
            .set(Game::getPlatforms,g.getPlatforms())
            .set(Game::getLanguages,g.getLanguages())
            .set(Game::getMinimumRequirements,g.getMinimumRequirements())
            .set(Game::getRecommendedRequirements,g.getRecommendedRequirements())
            .set(Game::getFeaturedSort,g.getFeaturedSort())
            .set(Game::getUpdatedAt,g.getUpdatedAt()));
        return changed(id);
    }
    @Override @Transactional public AdminGameDetailVO status(long id,UpdateGameStatusDTO dto){
        Game g=price.lockGame(id);mutable(g);GameStatus target=dto.status();GameStatus current=GameStatus.fromCode(g.getStatus());
        if(target!=GameStatus.ON_SALE&&target!=GameStatus.OFF_SALE)throw ApiParamSupport.invalidField("status","仅允许上架或下架");
        if(target==current)return query.adminDetail(id);
        if(current==GameStatus.DRAFT&&target==GameStatus.OFF_SALE)throw error(ErrorCode.GAME_STATE_CONFLICT);
        if(target==GameStatus.ON_SALE)saleReady(g);
        games.update(null,new LambdaUpdateWrapper<Game>().eq(Game::getId,id).set(Game::getStatus,target.code()).set(Game::getUpdatedAt,now()));
        return changed(id);
    }
    @Override @Transactional public AdminGameDetailVO terms(long id,UpdateGameTermsDTO dto){
        Game g=price.lockGame(id);List<Long> categories=ids(dto.categoryIds(),"categoryIds",20,true);List<Long> tags=ids(dto.tagIds(),"tagIds",20,true);
        taxonomy.validateTerms(categories,tags,true);
        Set<Long> target=new TreeSet<>();target.addAll(categories);target.addAll(tags);
        if(g.getStatus()==GameStatus.ARCHIVED.code()){
            Set<Long> previous=new HashSet<>();links.terms(id).forEach(t->previous.add(t.getId()));
            if(!previous.containsAll(target))throw error(ErrorCode.GAME_STATE_CONFLICT);
        }
        try{links.clear(id);for(long term:target)links.add(id,term);}
        catch(DataIntegrityViolationException e){throw error(ErrorCode.TERM_IN_USE);}
        games.update(null,new LambdaUpdateWrapper<Game>().eq(Game::getId,id).set(Game::getUpdatedAt,now()));
        return changed(id);
    }
    @Override @Transactional public void archive(long id){
        Game g=price.lockGame(id);
        if(g.getStatus()==GameStatus.ARCHIVED.code())return;
        if(g.getStatus()==GameStatus.ON_SALE.code())throw error(ErrorCode.GAME_STATE_CONFLICT);
        games.update(null,new LambdaUpdateWrapper<Game>().eq(Game::getId,id).set(Game::getStatus,GameStatus.ARCHIVED.code()).set(Game::getUpdatedAt,now()));
        cache.invalidateAfterCommit(id);
    }
}
