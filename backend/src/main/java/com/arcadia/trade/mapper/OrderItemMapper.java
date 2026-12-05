package com.arcadia.trade.mapper;
// AI 辅助生成（S4.4）：冻结的交易契约。
import org.apache.ibatis.annotations.*;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.time.LocalDateTime;import java.util.List;
import com.arcadia.trade.entity.OrderItem;
@Mapper public interface OrderItemMapper extends BaseMapper<OrderItem>{
    @Select("SELECT * FROM order_items WHERE order_id=#{id} ORDER BY game_id") List<OrderItem> lines(@Param("id") long id);
}
