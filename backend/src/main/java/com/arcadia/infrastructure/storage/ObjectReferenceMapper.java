package com.arcadia.infrastructure.storage;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

// AI 辅助生成（S4.1）：遵循 S1.4 §3.3，跨表只读核查 users.avatar_key 与 game_media.object_key 引用，不依赖具体业务模块。
@Mapper
public interface ObjectReferenceMapper {
    int countReferences(@Param("objectKey") String objectKey);
}
