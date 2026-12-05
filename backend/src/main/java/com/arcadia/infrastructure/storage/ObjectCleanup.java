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
     * 事务提交后核实两表均无引用再尝试删除旧对象；若无法确认或删除失败，记录可检索运维日志，不影响已提交业务。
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
            boolean deleted = fileStorageService.delete(oldObjectKey);
            if (!deleted) {
                log.warn("[OSS-DEFERRED-CLEANUP] key={} reason={} action=VERIFY_REFS_AND_TTL_BEFORE_DELETE", oldObjectKey, reason);
            }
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
                log.warn("[OSS-DEFERRED-CLEANUP] key={} reason=UNCERTAIN_TX_{} checkError={} action=VERIFY_DB_REFS_BEFORE_DELETE",
                    uploadedObjectKey, context, ex.getClass().getSimpleName());
                return;
            }
        }
        boolean deleted = fileStorageService.delete(uploadedObjectKey);
        if (!deleted) {
            log.warn("[OSS-DEFERRED-CLEANUP] key={} reason=TX_ROLLBACK_{} action=VERIFY_DB_REFS_BEFORE_DELETE",
                uploadedObjectKey, context);
        }
    }
}
