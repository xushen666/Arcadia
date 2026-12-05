package com.arcadia.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// AI 辅助生成（S3/S4.1）：使用 MyBatis-Plus MySQL 分页，并按 S1.4 §3.4 仅扫描显式标注 @Mapper 的数据访问接口。
@Configuration
@MapperScan(
    basePackages = {
        "com.arcadia.user.mapper",
        "com.arcadia.catalog.mapper",
        "com.arcadia.library.mapper",
        "com.arcadia.trade.mapper",
        "com.arcadia.notification.mapper",
        "com.arcadia.operation.mapper",
        "com.arcadia.infrastructure.storage"
    },
    annotationClass = Mapper.class
)
public class MybatisPlusConfig {
    @Bean
    MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(100L);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
