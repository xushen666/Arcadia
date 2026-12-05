package com.arcadia.operation;
import com.arcadia.operation.dto.ReportRangeDTO;
import com.arcadia.common.exception.BusinessException;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
// AI 辅助生成（S4.6）：DST 自然日转换不等于固定 24 小时。
class ReportRangeTest {
    @Test void daylightSavingDayBoundaries(){
        var spring=ReportRangeDTO.parse("2024-03-10","2024-03-11","America/New_York");
        assertEquals(23,Duration.between(spring.startUtc(),spring.endUtc()).toHours());
        var autumn=ReportRangeDTO.parse("2024-11-03","2024-11-04","America/New_York");
        assertEquals(25,Duration.between(autumn.startUtc(),autumn.endUtc()).toHours());
    }
    @Test void defaultsAndInvalidRanges(){
        var r=ReportRangeDTO.parse(null,null,null);assertEquals("Asia/Shanghai",r.zone().getId());assertEquals(7,ChronoUnit.DAYS.between(r.startDate(),r.endDate()));
        assertThrows(BusinessException.class,()->ReportRangeDTO.parse("2024-01-01",null,null));
        assertThrows(BusinessException.class,()->ReportRangeDTO.parse("2024-01-01","2025-01-03",null));
        assertThrows(BusinessException.class,()->ReportRangeDTO.parse("2024-02-30","2024-03-01",null));
        assertThrows(BusinessException.class,()->ReportRangeDTO.parse(null,null,"+08:00"));
    }
}
