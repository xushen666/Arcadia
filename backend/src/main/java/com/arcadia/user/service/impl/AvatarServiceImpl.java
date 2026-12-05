package com.arcadia.user.service.impl;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.common.web.ApiParamSupport;
import com.arcadia.infrastructure.storage.FileStorageService;
import com.arcadia.infrastructure.storage.ImageValidator;
import com.arcadia.infrastructure.storage.ObjectCleanup;
import com.arcadia.user.entity.User;
import com.arcadia.user.mapper.UserMapper;
import com.arcadia.user.service.AvatarService;
import com.arcadia.user.vo.AvatarResultVO;
import java.time.LocalDateTime;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

// AI 辅助生成（S4.1）：头像上传替换与删除（API-07～08，遵循 S1.4 §5.4 与 S1.5 A06）。
@Service
public class AvatarServiceImpl implements AvatarService {
    private final UserMapper userMapper;
    private final ImageValidator imageValidator;
    private final FileStorageService fileStorageService;
    private final ObjectCleanup objectCleanup;
    private final TransactionTemplate transactionTemplate;

    public AvatarServiceImpl(
        UserMapper userMapper,
        ImageValidator imageValidator,
        FileStorageService fileStorageService,
        ObjectCleanup objectCleanup,
        TransactionTemplate transactionTemplate
    ) {
        this.userMapper = userMapper;
        this.imageValidator = imageValidator;
        this.fileStorageService = fileStorageService;
        this.objectCleanup = objectCleanup;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public AvatarResultVO uploadOrReplaceAvatar(long userId, MultipartFile file) {
        ImageValidator.ValidatedImage validated = imageValidator.validateAvatar(file);
        String newKey = fileStorageService.generateAvatarKey(userId, validated.extension());

        // 先在数据库事务外上传新唯一对象，避免网络 I/O 长期占用行锁（S1.4 §5.4）
        fileStorageService.upload(newKey, validated.bytes(), validated.contentType());

        String previousKey;
        try {
            previousKey = transactionTemplate.execute(status -> {
                User locked = userMapper.selectByIdForUpdate(userId);
                if (locked == null) {
                    throw new BusinessException(ErrorCode.UNAUTHENTICATED);
                }
                String oldKey = locked.getAvatarKey();
                LocalDateTime nowUtc = ApiParamSupport.toUtcDateTime(ApiParamSupport.nowUtc());
                userMapper.updateAvatarKey(userId, newKey, nowUtc);
                return oldKey;
            });
        } catch (TransactionSystemException ex) {
            objectCleanup.compensateFailedUpload(newKey, true, "AVATAR_UPLOAD");
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        } catch (BusinessException ex) {
            objectCleanup.compensateFailedUpload(newKey, false, "AVATAR_UPLOAD");
            throw ex;
        } catch (DataAccessException ex) {
            objectCleanup.compensateFailedUpload(newKey, false, "AVATAR_UPLOAD");
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        } catch (RuntimeException ex) {
            objectCleanup.compensateFailedUpload(newKey, true, "AVATAR_UPLOAD");
            throw ex;
        }

        if (previousKey != null && !previousKey.equals(newKey)) {
            objectCleanup.cleanupReplacedOrRemovedKey(previousKey, "AVATAR_REPLACED");
        }
        String resolvedUrl = fileStorageService.resolveUrl(newKey);
        if (resolvedUrl == null) {
            throw new BusinessException(ErrorCode.STORAGE_UNAVAILABLE);
        }
        return new AvatarResultVO(resolvedUrl);
    }

    @Override
    public void deleteAvatar(long userId) {
        String removedKey = transactionTemplate.execute(status -> {
            User locked = userMapper.selectByIdForUpdate(userId);
            if (locked == null) {
                throw new BusinessException(ErrorCode.UNAUTHENTICATED);
            }
            String oldKey = locked.getAvatarKey();
            if (oldKey != null) {
                LocalDateTime nowUtc = ApiParamSupport.toUtcDateTime(ApiParamSupport.nowUtc());
                userMapper.updateAvatarKey(userId, null, nowUtc);
            }
            return oldKey;
        });

        if (removedKey != null) {
            objectCleanup.cleanupReplacedOrRemovedKey(removedKey, "AVATAR_DELETED");
        }
    }
}
