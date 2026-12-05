package com.arcadia.notification.mapper;
// AI 辅助生成（S4.5）：按 S1.5 A01 有限邮件周期及租约协议。
import org.apache.ibatis.annotations.*;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.time.LocalDateTime;
import java.util.List;
import com.arcadia.notification.entity.EmailTask;
@Mapper public interface EmailTaskMapper extends BaseMapper<EmailTask>{
    @Select("SELECT * FROM email_tasks WHERE order_id=#{id} AND email_type=0") EmailTask byOrder(@Param("id") long id);
    @Select("SELECT * FROM email_tasks WHERE id=#{id} FOR UPDATE") EmailTask lock(@Param("id") long id);
    @Select("SELECT * FROM email_tasks WHERE status=0 AND next_retry_at <= #{now} ORDER BY next_retry_at,id LIMIT 20") List<EmailTask> due(@Param("now") LocalDateTime now);
    @Select("SELECT id FROM email_tasks WHERE status=1 AND lease_until <= #{now} ORDER BY lease_until,id LIMIT 100") List<Long> expired(@Param("now") LocalDateTime now);
    @Select("""
      <script>SELECT e.* FROM email_tasks e JOIN orders o ON o.id=e.order_id WHERE 1=1
      <if test="orderNo != null">AND o.order_no=#{orderNo}</if>
      <if test="status != null">AND e.status=#{status}</if>
      <if test="start != null">AND e.created_at &gt;= #{start}</if>
      <if test="end != null">AND e.created_at &lt; #{end}</if>
      <choose><when test="sort == 'UPDATED_AT'">ORDER BY e.updated_at DESC,e.id DESC</when><otherwise>ORDER BY e.created_at DESC,e.id DESC</otherwise></choose></script>
      """)
    IPage<EmailTask> page(IPage<EmailTask> page,@Param("orderNo") String orderNo,@Param("status") Integer status,@Param("start") LocalDateTime start,@Param("end") LocalDateTime end,@Param("sort") String sort);
}
