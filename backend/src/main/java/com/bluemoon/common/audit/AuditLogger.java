package com.bluemoon.common.audit;

/**
 * Interface công khai AuditLogger
 * Dùng chung cho toàn bộ các module: AAS, HOM, HRM, FIN, PRK, REP
 * FR-AAS-008, NFR-AUD-001
 *
 * <p>Implementation phải đảm bảo ghi log trong transaction REQUIRES_NEW
 * để không bị rollback khi các transaction nghiệp vụ thất bại
 * (đặc biệt với LOGIN_FAILED, ACCESS_DENIED).</p>
 */
public interface AuditLogger {

    /**
     * Ghi một bản ghi audit log bất biến.
     *
     * @param request thông tin bản ghi cần lưu
     */
    void log(AuditLogRequest request);

    /**
     * Ghi log nhanh với thông tin tối thiểu (tiện ích nội bộ).
     */
    default void log(String actorUsername, String actionType, String targetType, String targetId, String details) {
        log(AuditLogRequest.builder()
                .actorUsername(actorUsername)
                .actionType(actionType)
                .targetType(targetType)
                .targetId(targetId)
                .details(details)
                .build());
    }
}
