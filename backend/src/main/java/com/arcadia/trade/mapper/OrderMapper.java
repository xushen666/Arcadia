package com.arcadia.trade.mapper;
// AI 辅助生成（S4.4）：冻结的交易契约。
import org.apache.ibatis.annotations.*;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.time.LocalDateTime;import java.util.List;
import com.arcadia.trade.entity.Order;
@Mapper public interface OrderMapper extends BaseMapper<Order>{
    @Select("SELECT * FROM orders WHERE order_no=#{no} FOR UPDATE") Order lock(@Param("no") String no);
    @Select("SELECT * FROM orders WHERE user_id=#{uid} AND request_id=#{key}") Order byRequest(@Param("uid") long uid,@Param("key") String key);
    @Select("SELECT * FROM orders WHERE order_no=#{no}") Order byNo(@Param("no") String no);
    @Select("SELECT order_no FROM orders WHERE status=0 AND expires_at <= #{now} ORDER BY expires_at,id LIMIT 100") List<String> expired(@Param("now") LocalDateTime now);
}
