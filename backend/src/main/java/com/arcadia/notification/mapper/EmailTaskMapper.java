package com.arcadia.notification.mapper;
// AI 辅助生成（S4.4）：冻结的交易契约。
import org.apache.ibatis.annotations.*;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.time.LocalDateTime;import java.util.List;
import com.arcadia.notification.entity.EmailTask;
@Mapper public interface EmailTaskMapper extends BaseMapper<EmailTask>{
    @Select("SELECT * FROM email_tasks WHERE order_id=#{id} AND email_type=0") EmailTask byOrder(@Param("id") long id);
}
