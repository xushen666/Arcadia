package com.arcadia.trade.mapper;
// AI 辅助生成（S4.4）：冻结的交易契约。
import org.apache.ibatis.annotations.*;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.time.LocalDateTime;import java.util.List;
import com.arcadia.trade.entity.CartItem;
@Mapper public interface CartItemMapper extends BaseMapper<CartItem>{
    @Select("SELECT * FROM cart_items WHERE user_id=#{uid} AND game_id=#{gid} FOR UPDATE") CartItem lock(@Param("uid") long userId,@Param("gid") long gameId);
}
