package com.bluemoon.common.audit;

import lombok.Builder;
import lombok.Getter;

/**
 * Request object để ghi Audit Log
 * Dùng chung cho tất cả các module: AAS, HOM, HRM, FIN, PRK, REP
 */
@Getter
@Builder
public class AuditLogRequest {

    /** ID người thực hiện (null nếu chưa xác thực) */
    private final Long actorId;

    /** Username người thực hiện (bắt buộc) */
    private final String actorUsername;

    /** Role tại thời điểm thực hiện */
    private final String actorRole;

    /** Loại hành động – xem AuditActionType */
    private final String actionType;

    /** Loại đối tượng bị tác động – xem AuditTargetType */
    private final String targetType;

    /** ID đối tượng bị tác động */
    private final String targetId;

    /** Chi tiết thay đổi dạng JSON/text. KHÔNG được chứa mật khẩu */
    private final String details;

    /** Địa chỉ IP client */
    private final String clientIp;
}
