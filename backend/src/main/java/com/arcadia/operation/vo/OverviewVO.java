package com.arcadia.operation.vo;
// AI 辅助生成（S4.6）：只读业务统计及日志查询，不增加统计表。
import java.time.*;import java.util.List;import com.arcadia.operation.enums.ActivityType;
public record OverviewVO(ReportRangeVO range,long registeredPlayers,long onSaleGames,String simulatedRevenue,long completedOrders,long gamesSold){}
