package com.arcadia.library.mapper;
// AI 辅助生成（S4.3）：沿用冻结的业务契约。
import com.arcadia.library.entity.GameEntitlement;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.*;
import java.util.List;
@Mapper public interface GameEntitlementMapper extends BaseMapper<GameEntitlement>{
    @Select("SELECT * FROM game_entitlements WHERE user_id=#{userId} AND game_id=#{gameId} FOR UPDATE")
    GameEntitlement lock(@Param("userId") long userId,@Param("gameId") long gameId);
    @Select("""
      <script>SELECT e.* FROM game_entitlements e JOIN games g ON g.id=e.game_id WHERE e.user_id=#{userId}
      <if test="keyword != null">AND g.name LIKE CONCAT('%',#{keyword},'%')</if>
      <if test="categories != null and !categories.isEmpty()">AND EXISTS (SELECT 1 FROM game_terms t WHERE t.game_id=g.id AND t.term_id IN
      <foreach collection="categories" item="id" open="(" separator="," close=")">#{id}</foreach>)</if>
      <choose><when test="sort == 'NAME'">ORDER BY g.name,e.id DESC</when><otherwise>ORDER BY e.acquired_at DESC,e.id DESC</otherwise></choose>
      </script>
      """)
    IPage<GameEntitlement> page(IPage<GameEntitlement> page,@Param("userId") long userId,@Param("keyword") String keyword,@Param("categories") List<Long> categories,@Param("sort") String sort);
}
