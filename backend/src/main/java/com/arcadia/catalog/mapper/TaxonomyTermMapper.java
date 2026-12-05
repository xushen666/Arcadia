package com.arcadia.catalog.mapper;
import com.arcadia.catalog.entity.TaxonomyTerm;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
// AI 辅助生成（S4.2）：参数绑定与商品行锁。
@Mapper
public interface TaxonomyTermMapper extends BaseMapper<TaxonomyTerm> {
    @Select("SELECT * FROM taxonomy_terms WHERE id=#{id} FOR UPDATE")
    TaxonomyTerm lock(@Param("id") long id);
}
