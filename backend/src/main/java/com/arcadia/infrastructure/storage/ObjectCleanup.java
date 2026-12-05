package com.arcadia.infrastructure.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

// AI 辅助生成（S4.1）：落实 S1.4 §5.4 与 S1.5 A06 对象清理和可检索脱敏待清理日志。
@Component
public class ObjectCleanup {
    private static final Logger log = LoggerFactory.getLogger(ObjectCleanup.class);

    private final ObjectReferenceMapper objectReferenceMapper;
    private final FileStorageService fileStorageService;

    public ObjectCleanup(ObjectReferenceMapper objectReferenceMapper, FileStorageService fileStorageService) {
        this.objectReferenceMapper = objectReferenceMapper;
        this.fileStorageService = fileStorageService;
    }

    /**
     * 旧对象可能仍被缓存或有效 URL 使用。记录待清理日志，运维确认访问期结束且两表无引用后才删除。
     */
    public void cleanupReplacedOrRemovedKey(String oldObjectKey, String reason) {
        if (oldObjectKey == null || oldObjectKey.isBlank()) {
            return;
        }
        try {
            int refs = objectReferenceMapper.countReferences(oldObjectKey);
            if (refs > 0) {
                log.info("[OSS-CLEANUP-SKIP] key={} reason={} activeReferences={}", oldObjectKey, reason, refs);
                return;
            }
            log.warn("[OSS-DEFERRED-CLEANUP] key={} reason={} recordedAt={} action=VERIFY_REFS_AND_ACCESS_WINDOW_BEFORE_DELETE",
                oldObjectKey, reason, java.time.Instant.now());
        } catch (Exception ex) {
            log.warn("[OSS-DEFERRED-CLEANUP] key={} reason={} checkError={} action=VERIFY_DB_REFS_BEFORE_DELETE",
                oldObjectKey, reason, ex.getClass().getSimpleName());
        }
    }

    /**
     * 数据库写入确定失败时补偿清理刚上传的新对象；不确定失败时先重新核实权威数据库引用。
     */
    public void compensateFailedUpload(String uploadedObjectKey, boolean outcomeUncertain, String context) {
        if (uploadedObjectKey == null || uploadedObjectKey.isBlank()) {
            return;
        }
        if (outcomeUncertain) {
            try {
                int refs = objectReferenceMapper.countReferences(uploadedObjectKey);
                if (refs > 0) {
                    log.info("[OSS-COMPENSATE-ABORT] key={} context={} committedReferences={}", uploadedObjectKey, context, refs);
                    return;
                }
            } catch (Exception ex) {
                log.warn("[OSS-DEFERRED-CLEANUP] key={} reason=UNCERTAIN_TX_{} checkError={} action=VERIFY_REFS_AND_ACCESS_WINDOW_BEFORE_DELETE",
                    uploadedObjectKey, context, ex.getClass().getSimpleName());
                return;
            }
            // 无引用不证明从未提交：可能已被后续请求替换并生成有效 URL。
            log.warn("[OSS-DEFERRED-CLEANUP] key={} reason=UNCERTAIN_TX_{} recordedAt={} action=VERIFY_REFS_AND_ACCESS_WINDOW_BEFORE_DELETE",
                uploadedObjectKey, context, java.time.Instant.now());
            return;
        }
        boolean deleted = fileStorageService.delete(uploadedObjectKey);
        if (!deleted) {
            log.warn("[OSS-DEFERRED-CLEANUP] key={} reason=TX_ROLLBACK_{} action=VERIFY_DB_REFS_BEFORE_DELETE",
                uploadedObjectKey, context);
        }
    }
}
