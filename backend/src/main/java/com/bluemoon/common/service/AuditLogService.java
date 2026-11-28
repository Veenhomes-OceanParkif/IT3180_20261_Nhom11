package com.bluemoon.common.service;

import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.entity.AuditLog;
import com.bluemoon.common.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Triển khai AuditLogger – ghi log bất biến trong REQUIRES_NEW transaction
 * FR-AAS-008, BR-AAS-006, NFR-AUD-001
 *
 * <p>Dùng Propagation.REQUIRES_NEW để đảm bảo audit log KHÔNG bị rollback
 * dù transaction nghiệp vụ gốc thất bại (ví dụ: LOGIN_FAILED, ACCESS_DENIED).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditLogService implements AuditLogger {

    private final AuditLogRepository auditLogRepository;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(AuditLogRequest request) {
        try {
            AuditLog auditLog = AuditLog.builder()
                    .actorId(request.getActorId())
                    .actorUsername(request.getActorUsername() != null ? request.getActorUsername() : "UNKNOWN")
                    .actorRole(request.getActorRole())
                    .actionType(request.getActionType())
                    .targetType(request.getTargetType())
                    .targetId(request.getTargetId())
                    .details(request.getDetails())
                    .clientIp(request.getClientIp())
                    .build();

            auditLogRepository.save(auditLog);
        } catch (Exception e) {
            // Không được ném exception từ audit log – log lỗi nhưng không dừng luồng nghiệp vụ
            log.error("[AUDIT] Không thể ghi audit log. actionType={}, actorUsername={}, error={}",
                    request.getActionType(), request.getActorUsername(), e.getMessage(), e);
        }
    }
}
