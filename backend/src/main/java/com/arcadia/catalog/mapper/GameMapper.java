package com.arcadia.catalog.mapper;
import com.arcadia.catalog.entity.Game;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
// AI 辅助生成（S4.2）：参数绑定与商品行锁。
@Mapper
public interface GameMapper extends BaseMapper<Game> {
    @Select("SELECT * FROM games WHERE id=#{id} FOR UPDATE")
    Game lock(@Param("id") long id);
}
