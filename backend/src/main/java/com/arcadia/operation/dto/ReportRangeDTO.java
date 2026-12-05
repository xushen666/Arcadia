package com.arcadia.operation.dto;
// AI 辅助生成（S4.6）：只读业务统计及日志查询，不增加统计表。
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import com.arcadia.common.web.ApiParamSupport;
import com.arcadia.operation.vo.ReportRangeVO;
public record ReportRangeDTO(LocalDate startDate,LocalDate endDate,ZoneId zone){
    public static ReportRangeDTO parse(String start,String end,String timezone){
        String tz=timezone==null?"Asia/Shanghai":timezone;
        if(!ZoneId.getAvailableZoneIds().contains(tz))throw ApiParamSupport.invalidField("timezone","必须为有效 IANA 时区");
        ZoneId zone=ZoneId.of(tz);LocalDate first,last;
        if(start==null&&end==null){last=LocalDate.now(zone).plusDays(1);first=last.minusDays(7);}
        else{
            if(start==null||end==null)throw ApiParamSupport.invalidField("startDate","日期必须成对提供");
            first=date(start,"startDate");last=date(end,"endDate");
        }
        long days=ChronoUnit.DAYS.between(first,last);
        if(days<1||days>366)throw ApiParamSupport.invalidField("endDate","范围必须为 1～366 个自然日（结束不包含）");
        return new ReportRangeDTO(first,last,zone);
    }
    private static LocalDate date(String raw,String field){
        try{if(!raw.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))throw new DateTimeException("format");LocalDate d=LocalDate.parse(raw);if(d.getYear()<1001||d.getYear()>9998)throw new DateTimeException("range");return d;}
        catch(DateTimeException e){throw ApiParamSupport.invalidField(field,"无效日期或超出 UTC 数据库存储范围");}
    }
    public LocalDateTime utc(LocalDate day){return LocalDateTime.ofInstant(day.atStartOfDay(zone).toInstant(),ZoneOffset.UTC);}
    public LocalDateTime startUtc(){return utc(startDate);}
    public LocalDateTime endUtc(){return utc(endDate);}
    public ReportRangeVO view(){return new ReportRangeVO(startDate,endDate,zone.getId());}
}
