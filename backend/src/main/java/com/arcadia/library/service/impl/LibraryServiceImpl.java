package com.arcadia.library.service.impl;
// AI 辅助生成（S4.3）：沿用冻结的业务契约。
import java.time.*;
import java.util.*;
import com.arcadia.common.result.*;
import com.arcadia.catalog.vo.*;
import com.arcadia.catalog.enums.*;
import com.arcadia.library.vo.*;
import com.arcadia.common.exception.*;
import com.arcadia.common.web.ApiParamSupport;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
import com.arcadia.library.dto.LibraryQueryDTO;
import com.arcadia.library.entity.GameEntitlement;
import com.arcadia.library.mapper.GameEntitlementMapper;
import com.arcadia.library.service.LibraryService;
import com.arcadia.catalog.service.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
@Service public class LibraryServiceImpl implements LibraryService {
    private final GameEntitlementMapper mapper;private final GameQueryService games;private final TaxonomyService taxonomy;
    public LibraryServiceImpl(GameEntitlementMapper mapper,GameQueryService games,TaxonomyService taxonomy){this.mapper=mapper;this.games=games;this.taxonomy=taxonomy;}
    private LambdaQueryWrapper<GameEntitlement> pair(long userId,long gameId){return new LambdaQueryWrapper<GameEntitlement>().eq(GameEntitlement::getUserId,userId).eq(GameEntitlement::getGameId,gameId);}
    @Override @Transactional(readOnly=true) public PageResult<LibraryItemVO> list(long userId,LibraryQueryDTO q){
        taxonomy.validateTerms(q.categoryIds(),List.of(),false);
        var page=mapper.page(new Page<GameEntitlement>(q.page(),q.pageSize()),userId,ApiParamSupport.escapeLike(q.keyword()),q.categoryIds(),q.sortBy());
        return new PageResult<>(page.getRecords().stream().map(e->new LibraryItemVO(games.related(e.getGameId()),ApiParamSupport.toInstant(e.getAcquiredAt()))).toList(),page.getTotal(),q.page(),q.pageSize(),page.getPages());
    }
    @Override @Transactional(readOnly=true) public LibraryDetailVO detail(long userId,long gameId){
        var entitlement=mapper.selectOne(pair(userId,gameId));if(entitlement==null)throw error(ErrorCode.GAME_NOT_FOUND);
        var d=games.adminDetail(gameId); // 内部投影，不产生 VIEW，不直接返回管理员 VO
        var hero=d.media().stream().filter(m->m.mediaType()==MediaType.HERO).map(MediaVO::url).filter(Objects::nonNull).findFirst().orElse(null);
        var shots=d.media().stream().filter(m->m.mediaType()==MediaType.SCREENSHOT).toList();
        return new LibraryDetailVO(games.related(gameId),ApiParamSupport.toInstant(entitlement.getAcquiredAt()),d.shortDescription(),d.description(),d.developer(),d.publisher(),d.releaseDate(),hero,shots,d.categories(),d.tags(),d.platforms(),d.languages(),d.minimumRequirements(),d.recommendedRequirements());
    }
    @Override public boolean owned(long userId,long gameId){return mapper.selectCount(pair(userId,gameId))>0;}
    @Override @Transactional(propagation=Propagation.MANDATORY) public boolean ownedLocked(long userId,long gameId){return mapper.lock(userId,gameId)!=null;}
    @Override public Set<Long> ownedIds(long userId,List<Long> ids){if(ids.isEmpty())return Set.of();return mapper.selectList(new LambdaQueryWrapper<GameEntitlement>().eq(GameEntitlement::getUserId,userId).in(GameEntitlement::getGameId,ids)).stream().map(GameEntitlement::getGameId).collect(Collectors.toSet());}
    @Override @Transactional(propagation=Propagation.MANDATORY) public void grant(long userId,long gameId,long orderItemId,LocalDateTime at){
        GameEntitlement e=new GameEntitlement();e.setUserId(userId);e.setGameId(gameId);e.setOrderItemId(orderItemId);e.setAcquiredAt(at);mapper.insert(e);
    }
}
