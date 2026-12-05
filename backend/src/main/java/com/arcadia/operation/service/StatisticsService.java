package com.arcadia.operation.service;
// AI 辅助生成（S4.6）：只读业务统计及日志查询，不增加统计表。
import com.arcadia.operation.dto.*;import com.arcadia.operation.vo.*;
public interface StatisticsService{OverviewVO overview(ReportRangeDTO range);SalesReportVO sales(ReportQueryDTO q);BrowseReportVO browse(ReportQueryDTO q);}
