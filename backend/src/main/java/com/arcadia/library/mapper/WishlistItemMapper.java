package com.arcadia.library.mapper;
// AI 辅助生成（S4.3）：沿用冻结的业务契约。
import com.arcadia.library.entity.WishlistItem;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
@Mapper public interface WishlistItemMapper extends BaseMapper<WishlistItem>{
    @Select("SELECT * FROM wishlist_items WHERE user_id=#{userId} AND game_id=#{gameId} FOR UPDATE")
    WishlistItem lock(@Param("userId") long userId,@Param("gameId") long gameId);
    @Select("""
      <script>SELECT w.* FROM wishlist_items w JOIN games g ON g.id=w.game_id WHERE w.user_id=#{userId}
      <choose><when test="sort == 'PRICE'">ORDER BY (g.status != 1), CASE WHEN g.status=1 THEN COALESCE((SELECT p.sale_price FROM promotions p WHERE p.game_id=g.id AND p.enabled=1 AND p.start_at &lt;= #{now} AND p.end_at &gt; #{now} ORDER BY p.id LIMIT 1),g.original_price) ELSE NULL END,w.id DESC</when>
      <otherwise>ORDER BY w.created_at DESC,w.id DESC</otherwise></choose></script>
      """)
    IPage<WishlistItem> page(IPage<WishlistItem> page,@Param("userId") long userId,@Param("sort") String sort,@Param("now") LocalDateTime now);
}
