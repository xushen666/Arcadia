package com.arcadia.catalog.service.impl;
import com.arcadia.catalog.cache.CatalogCache;
import com.arcadia.catalog.dto.*;
import com.arcadia.catalog.entity.TaxonomyTerm;
import com.arcadia.catalog.enums.TermType;
import com.arcadia.catalog.mapper.*;
import com.arcadia.catalog.service.TaxonomyService;
import com.arcadia.catalog.vo.*;
import com.arcadia.common.exception.*;
import com.arcadia.common.result.PageResult;
import com.arcadia.common.web.ApiParamSupport;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
// AI 辅助生成（S4.2）：分类类型不变，受引用限制删除，写入提交后失效。
@Service
public class TaxonomyServiceImpl implements TaxonomyService {
    private final TaxonomyTermMapper terms; private final GameTermMapper links; private final CatalogCache cache;
    public TaxonomyServiceImpl(TaxonomyTermMapper terms,GameTermMapper links,CatalogCache cache){this.terms=terms;this.links=links;this.cache=cache;}
    public static TermVO view(TaxonomyTerm t){return new TermVO(t.getId().toString(),t.getName(),TermType.fromCode(t.getType()),t.getSortOrder());}
    private AdminTermVO admin(TaxonomyTerm t){return new AdminTermVO(t.getId().toString(),t.getName(),TermType.fromCode(t.getType()),t.getSortOrder(),links.count(t.getId()),ApiParamSupport.toInstant(t.getCreatedAt()));}
    @Override public List<TermVO> list(TermType type){
        return terms.selectList(new LambdaQueryWrapper<TaxonomyTerm>().eq(type!=null,TaxonomyTerm::getType,type==null?null:type.code())
            .orderByAsc(TaxonomyTerm::getType,TaxonomyTerm::getSortOrder,TaxonomyTerm::getId)).stream().map(TaxonomyServiceImpl::view).toList();
    }
    @Override public PageResult<AdminTermVO> adminList(AdminTermQueryDTO q){
        var w=new LambdaQueryWrapper<TaxonomyTerm>();
        if(q.type()!=null)w.eq(TaxonomyTerm::getType,q.type().code());
        if(q.keyword()!=null)w.like(TaxonomyTerm::getName,ApiParamSupport.escapeLike(q.keyword()));
        switch(q.sortBy()){
            case "NAME"->w.orderByAsc(TaxonomyTerm::getName,TaxonomyTerm::getId);
            case "CREATED_AT"->w.orderByDesc(TaxonomyTerm::getCreatedAt,TaxonomyTerm::getId);
            default->w.orderByAsc(TaxonomyTerm::getSortOrder,TaxonomyTerm::getId);
        }
        var page=terms.selectPage(new Page<>(q.page(),q.pageSize()),w);
        return new PageResult<>(page.getRecords().stream().map(this::admin).toList(),page.getTotal(),q.page(),q.pageSize(),page.getPages());
    }
    @Override @Transactional public AdminTermVO create(CreateTermDTO dto){
        if(dto.getType()==null)throw ApiParamSupport.invalidField("type","必须提供类型");
        TaxonomyTerm t=new TaxonomyTerm();t.setName(text(dto.getName(),"name",50,200,true));t.setType(dto.getType().code());
        t.setSortOrder(dto.has("sortOrder")?nonNegative(dto.getSortOrder(),"sortOrder"):0);t.setCreatedAt(now());
        try{terms.insert(t);}catch(DuplicateKeyException e){throw error(ErrorCode.TERM_NAME_EXISTS);}
        cache.invalidateAfterCommit(List.of());return admin(t);
    }
    @Override @Transactional public AdminTermVO update(long id,UpdateTermDTO dto){
        TaxonomyTerm t=terms.lock(id);if(t==null)throw error(ErrorCode.TERM_NOT_FOUND);
        if(dto.empty())throw error(ErrorCode.INVALID_PARAMETER);
        if(dto.has("name"))t.setName(text(dto.getName(),"name",50,200,true));
        if(dto.has("sortOrder"))t.setSortOrder(nonNegative(dto.getSortOrder(),"sortOrder"));
        try{terms.updateById(t);}catch(DuplicateKeyException e){throw error(ErrorCode.TERM_NAME_EXISTS);}
        cache.invalidateAfterCommit(links.games(id));return admin(t);
    }
    @Override @Transactional public void delete(long id){
        if(terms.lock(id)==null)throw error(ErrorCode.TERM_NOT_FOUND);
        if(links.count(id)>0)throw error(ErrorCode.TERM_IN_USE);
        try{terms.deleteById(id);}catch(DataIntegrityViolationException e){throw error(ErrorCode.TERM_IN_USE);}
        cache.invalidateAfterCommit(List.of());
    }
    @Override public void validateTerms(List<Long> categories,List<Long> tags,boolean lock){
        Map<Long,TermType> expected=new TreeMap<>();
        for(long id:categories)expected.put(id,TermType.CATEGORY);
        for(long id:tags)if(expected.put(id,TermType.TAG)!=null)throw error(ErrorCode.INVALID_TERM);
        for(var item:expected.entrySet()){
            TaxonomyTerm t=lock?terms.lock(item.getKey()):terms.selectById(item.getKey());
            if(t==null||t.getType()!=item.getValue().code())throw error(ErrorCode.INVALID_TERM);
        }
    }
}
