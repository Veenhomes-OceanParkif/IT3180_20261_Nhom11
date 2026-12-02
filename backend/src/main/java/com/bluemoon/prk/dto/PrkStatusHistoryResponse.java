package com.bluemoon.prk.dto;

import com.bluemoon.prk.entity.PrkHistoryTarget;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * EN: A status-history entry returned to authorized staff.
 * VI: Một bản ghi lịch sử trạng thái trả về cho nhân viên có quyền.
 */
@Getter
@Builder
public class PrkStatusHistoryResponse {

    private Long id;

    // EN: VEHICLE, REGISTRATION or PARKING_CARD.
    // VI: Đối tượng là phương tiện, đăng ký hoặc thẻ xe.
    private PrkHistoryTarget targetType;

    private Long targetId;

    private Long vehicleId;

    // EN: Null for the initial creation event.
    // VI: Null đối với sự kiện tạo mới đầu tiên.
    private String previousStatus;

    private String newStatus;

    // EN: Date when the change takes effect.
    // VI: Ngày thay đổi bắt đầu có hiệu lực.
    private LocalDate effectiveOn;

    private String reason;

    // EN: Actor information comes from the authenticated user.
    // VI: Thông tin người thực hiện lấy từ người dùng đã xác thực.
    private Long changedBy;

    private String changedByUsername;

    // EN: Actual timestamp when the event was recorded.
    // VI: Thời điểm thực tế ghi nhận sự kiện.
    private LocalDateTime recordedAt;
}