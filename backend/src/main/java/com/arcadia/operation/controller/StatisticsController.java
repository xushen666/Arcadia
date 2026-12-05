package com.arcadia.operation.controller;
// AI 辅助生成（S4.6）：只读业务统计及日志查询，不增加统计表。
import com.arcadia.operation.dto.*;import com.arcadia.operation.vo.*;import com.arcadia.operation.service.*;import com.arcadia.operation.enums.*;import com.arcadia.common.web.QueryParams;import com.arcadia.common.result.*;import jakarta.servlet.http.HttpServletRequest;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/admin/statistics")
public class StatisticsController {
    private final StatisticsService statistics;public StatisticsController(StatisticsService statistics){this.statistics=statistics;}
    private ReportRangeDTO range(QueryParams q){return ReportRangeDTO.parse(q.one("startDate"),q.one("endDate"),q.one("timezone"));}
    private ReportQueryDTO report(HttpServletRequest r){var q=new QueryParams(r,"startDate","endDate","timezone","limit");return new ReportQueryDTO(range(q),q.integer("limit",10,1,50));}
    @GetMapping("/overview") public Result<OverviewVO> overview(HttpServletRequest r){var q=new QueryParams(r,"startDate","endDate","timezone");return Result.success(statistics.overview(range(q)));}
    @GetMapping("/sales-report") public Result<SalesReportVO> sales(HttpServletRequest r){return Result.success(statistics.sales(report(r)));}
    @GetMapping("/browse-ranking") public Result<BrowseReportVO> browse(HttpServletRequest r){return Result.success(statistics.browse(report(r)));}
}
