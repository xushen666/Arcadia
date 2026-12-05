package com.arcadia.user.mapper;

import com.arcadia.user.entity.User;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

// AI 辅助生成（S4.1）：users 表数据访问接口，包含行锁读取、版本原子递增及管理分页查询。
@Mapper
public interface UserMapper extends BaseMapper<User> {
    User selectByIdForUpdate(@Param("id") Long id);

    int updateLastLoginIfUnchanged(
        @Param("id") Long id,
        @Param("expectedStatus") Integer expectedStatus,
        @Param("expectedAuthVersion") Integer expectedAuthVersion,
        @Param("lastLoginAt") LocalDateTime lastLoginAt,
        @Param("updatedAt") LocalDateTime updatedAt
    );

    int incrementPasswordAndAuthVersion(
        @Param("id") Long id,
        @Param("passwordHash") String passwordHash,
        @Param("updatedAt") LocalDateTime updatedAt
    );

    int updateAvatarKey(
        @Param("id") Long id,
        @Param("avatarKey") String avatarKey,
        @Param("updatedAt") LocalDateTime updatedAt
    );

    int incrementStatusAndAuthVersion(
        @Param("id") Long id,
        @Param("status") Integer status,
        @Param("updatedAt") LocalDateTime updatedAt
    );

    IPage<User> selectAdminPlayersPage(
        IPage<User> page,
        @Param("keyword") String keyword,
        @Param("status") Integer status,
        @Param("startAt") LocalDateTime startAt,
        @Param("endAt") LocalDateTime endAt,
        @Param("sortBy") String sortBy
    );
}
