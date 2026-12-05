package com.arcadia.user.service;

import com.arcadia.user.vo.AvatarResultVO;
import org.springframework.web.multipart.MultipartFile;

// AI 辅助生成（S4.1）：用户头像上传替换与删除服务接口（S1.4 §3.2.1）。
public interface AvatarService {
    AvatarResultVO uploadOrReplaceAvatar(long userId, MultipartFile file);

    void deleteAvatar(long userId);
}
