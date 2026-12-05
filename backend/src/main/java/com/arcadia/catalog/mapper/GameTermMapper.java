package com.arcadia.catalog.mapper;
import com.arcadia.catalog.entity.TaxonomyTerm;
import org.apache.ibatis.annotations.*;
import java.util.List;
// AI 辅助生成（S4.2）：联合主键关联显式维护。
@Mapper
public interface GameTermMapper {
    @Select("SELECT t.* FROM taxonomy_terms t JOIN game_terms gt ON gt.term_id=t.id WHERE gt.game_id=#{gameId} ORDER BY t.type,t.sort_order,t.id")
    List<TaxonomyTerm> terms(@Param("gameId") long gameId);
    @Select("SELECT game_id FROM game_terms WHERE term_id=#{termId} ORDER BY game_id")
    List<Long> games(@Param("termId") long termId);
    @Select("SELECT COUNT(*) FROM game_terms WHERE term_id=#{termId}")
    long count(@Param("termId") long termId);
    @Delete("DELETE FROM game_terms WHERE game_id=#{gameId}")
    int clear(@Param("gameId") long gameId);
    @Insert("INSERT INTO game_terms(game_id,term_id) VALUES(#{gameId},#{termId})")
    int add(@Param("gameId") long gameId,@Param("termId") long termId);
}
