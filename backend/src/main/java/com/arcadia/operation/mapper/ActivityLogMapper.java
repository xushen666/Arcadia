package com.arcadia.operation.mapper;
import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
// AI 辅助生成（S4.2）：只实现 Catalog 所依赖的 VIEW 登记，不提前开发后台日志查询。
@Mapper
public interface ActivityLogMapper {
    @Insert("INSERT INTO activity_logs(user_id,game_id,action_type,order_item_id,created_at) VALUES(#{userId,jdbcType=BIGINT},#{gameId},0,NULL,#{now})")
    int insertView(@Param("userId") Long userId,@Param("gameId") long gameId,@Param("now") LocalDateTime now);
    @Insert("INSERT INTO activity_logs(user_id,game_id,action_type,order_item_id,created_at) VALUES(#{userId},#{gameId},1,#{orderItemId},#{now})")
    int insertPurchase(@Param("userId") long userId,@Param("gameId") long gameId,@Param("orderItemId") long orderItemId,@Param("now") LocalDateTime now);
}
