package com.arcadia.operation.service.impl;
// AI 辅助生成（S4.6）：只读业务统计及日志查询，不增加统计表。
import com.arcadia.operation.dto.*;import com.arcadia.operation.vo.*;import com.arcadia.operation.mapper.StatisticsMapper;
import com.arcadia.operation.service.StatisticsService;
import com.arcadia.common.exception.*;
import java.math.BigDecimal;import java.time.*;import java.util.*;
import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;
@Service public class StatisticsServiceImpl implements StatisticsService{
    private final StatisticsMapper mapper;public StatisticsServiceImpl(StatisticsMapper mapper){this.mapper=mapper;}
    private long count(long value){if(value<0||value>9007199254740991L)throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);return value;}
    private String money(BigDecimal value){return (value==null?BigDecimal.ZERO:value).setScale(2).toPlainString();}
    @Override @Transactional(readOnly=true) public OverviewVO overview(ReportRangeDTO r){var t=mapper.totals(r.startUtc(),r.endUtc());return new OverviewVO(r.view(),count(mapper.players()),count(mapper.onSale()),money(t.revenue()),count(t.orders()),count(t.sold()));}
    @Override @Transactional(readOnly=true) public SalesReportVO sales(ReportQueryDTO q){
        var r=q.range();List<StatisticsMapper.DayBoundary> days=new ArrayList<>();
        for(LocalDate d=r.startDate();d.isBefore(r.endDate());d=d.plusDays(1))days.add(new StatisticsMapper.DayBoundary(d,r.utc(d),r.utc(d.plusDays(1))));
        var trend=mapper.trend(days).stream().map(d->new SalesDayVO(d.date(),money(d.revenue()),count(d.orders()),count(d.sold()))).toList();
        var games=mapper.games(r.startUtc(),r.endUtc(),q.limit()).stream().map(g->new GameSalesVO(g.id().toString(),g.name(),count(g.sold()),money(g.revenue()))).toList();
        var categories=mapper.categories(r.startUtc(),r.endUtc()).stream().map(c->new CategorySalesVO(c.id().toString(),c.name(),count(c.sold()),money(c.revenue()))).toList();
        return new SalesReportVO(r.view(),trend,games,categories);
    }
    @Override @Transactional(readOnly=true) public BrowseReportVO browse(ReportQueryDTO q){var r=q.range();return new BrowseReportVO(r.view(),mapper.browse(r.startUtc(),r.endUtc(),q.limit()).stream().map(g->new BrowseRankVO(g.id().toString(),g.name(),count(g.views()))).toList());}
}
