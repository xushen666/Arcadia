package com.arcadia.operation.mapper;
// AI 辅助生成（S4.6）：只读业务统计及日志查询，不增加统计表。
import java.time.*;import java.math.BigDecimal;import java.util.List;import org.apache.ibatis.annotations.*;
@Mapper public interface StatisticsMapper {
    record Totals(BigDecimal revenue,long orders,long sold){}
    record DayBoundary(LocalDate date,LocalDateTime startAt,LocalDateTime endAt){}
    record DayRow(LocalDate date,BigDecimal revenue,long orders,long sold){}
    record SalesRow(Long id,String name,long sold,BigDecimal revenue){}
    record BrowseRow(Long id,String name,long views){}
    @Select("SELECT COUNT(*) FROM users WHERE role=0") long players();
    @Select("SELECT COUNT(*) FROM games WHERE status=1") long onSale();
    Totals totals(@Param("start") LocalDateTime start,@Param("end") LocalDateTime end);
    List<DayRow> trend(@Param("days") List<DayBoundary> days);
    List<SalesRow> games(@Param("start") LocalDateTime start,@Param("end") LocalDateTime end,@Param("limit") int limit);
    List<SalesRow> categories(@Param("start") LocalDateTime start,@Param("end") LocalDateTime end);
    List<BrowseRow> browse(@Param("start") LocalDateTime start,@Param("end") LocalDateTime end,@Param("limit") int limit);
}
