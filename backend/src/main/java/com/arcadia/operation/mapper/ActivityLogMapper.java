package com.arcadia.operation.mapper;
// AI 辅助生成（S4.6）：只读业务统计及日志查询，不增加统计表。
import org.apache.ibatis.annotations.*;import java.time.LocalDateTime;
import com.baomidou.mybatisplus.core.metadata.IPage;
@Mapper public interface ActivityLogMapper {
    record ActivityRow(Long id,Long userId,String username,Long gameId,String gameName,Integer actionType,String orderNo,LocalDateTime createdAt){}
    @Insert("INSERT INTO activity_logs(user_id,game_id,action_type,order_item_id,created_at) VALUES(#{userId,jdbcType=BIGINT},#{gameId},0,NULL,#{now})")
    int insertView(@Param("userId") Long userId,@Param("gameId") long gameId,@Param("now") LocalDateTime now);
    @Insert("INSERT INTO activity_logs(user_id,game_id,action_type,order_item_id,created_at) VALUES(#{userId},#{gameId},1,#{orderItemId},#{now})")
    int insertPurchase(@Param("userId") long userId,@Param("gameId") long gameId,@Param("orderItemId") long orderItemId,@Param("now") LocalDateTime now);
    @Select("""
      <script>SELECT a.id,a.user_id,u.username,a.game_id,g.name AS game_name,a.action_type,o.order_no,a.created_at
      FROM activity_logs a LEFT JOIN users u ON u.id=a.user_id JOIN games g ON g.id=a.game_id
      LEFT JOIN order_items i ON i.id=a.order_item_id LEFT JOIN orders o ON o.id=i.order_id WHERE 1=1
      <if test="uid != null">AND a.user_id=#{uid}</if><if test="gid != null">AND a.game_id=#{gid}</if>
      <if test="type != null">AND a.action_type=#{type}</if>
      <if test="start != null">AND a.created_at &gt;= #{start}</if><if test="end != null">AND a.created_at &lt; #{end}</if>
      ORDER BY a.created_at DESC,a.id DESC</script>
      """)
    IPage<ActivityRow> page(IPage<ActivityRow> page,@Param("uid") Long uid,@Param("gid") Long gid,@Param("type") Integer type,@Param("start") LocalDateTime start,@Param("end") LocalDateTime end);
}
