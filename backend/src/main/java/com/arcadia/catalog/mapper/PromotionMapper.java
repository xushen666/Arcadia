package com.arcadia.catalog.mapper;
import com.arcadia.catalog.entity.Promotion;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
// AI 辅助生成（S4.2）：参数绑定与商品行锁。
@Mapper
public interface PromotionMapper extends BaseMapper<Promotion> {
    LocalDateTime nextBoundary(@Param("gameId") Long gameId,@Param("now") LocalDateTime now);
}
