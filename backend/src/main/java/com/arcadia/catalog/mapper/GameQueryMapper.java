package com.arcadia.catalog.mapper;
import com.arcadia.catalog.entity.Game;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
// AI 辅助生成（S4.2）：数据库端有效价、销量排序与组合筛选。
@Mapper
public interface GameQueryMapper {
    IPage<Game> page(IPage<Game> page,@Param("status") Integer status,@Param("keyword") String keyword,
        @Param("categories") List<Long> categories,@Param("tags") List<Long> tags,
        @Param("min") BigDecimal min,@Param("max") BigDecimal max,@Param("discount") boolean discount,
        @Param("free") boolean free,@Param("sort") String sort,@Param("now") LocalDateTime now);
    List<Game> home(@Param("section") String section,@Param("now") LocalDateTime now);
}
