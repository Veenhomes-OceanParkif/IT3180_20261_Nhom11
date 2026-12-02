package com.bluemoon.prk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * EN: Vehicle registration and processing — UC-PRK-002.
 * VI: Đăng ký phương tiện và quá trình xử lý — UC-PRK-002.
 *
 * EN: State transitions and required reasons are checked by the service.
 * VI: Service kiểm tra chuyển trạng thái và các lý do bắt buộc.
 */
@Entity
@Table(
        name = "prk_vehicle_registrations",
        indexes = {
                @Index(
                        name = "idx_prk_registration_vehicle",
                        columnList = "vehicle_id"
                ),
                @Index(
                        name = "idx_prk_registration_status",
                        columnList = "status"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class VehicleRegistration extends PrkBaseEntity {

    // EN: Vehicle associated with this registration.
    // VI: Phương tiện gắn với đăng ký này.
    @Column(name = "vehicle_id", nullable = false, updatable = false)
    private Long vehicleId;

    // EN: Apartment snapshot at submission; do not overwrite later.
    // VI: Căn hộ tại thời điểm tiếp nhận; không ghi đè về sau.
    @Column(name = "unit_id", nullable = false, updatable = false)
    private Long unitId;

    // EN: A new request always starts as PENDING.
    // VI: Yêu cầu mới luôn bắt đầu ở trạng thái PENDING.
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RegistrationStatus status = RegistrationStatus.PENDING;

    // EN: Staff account that received the request.
    // VI: Tài khoản nhân viên tiếp nhận yêu cầu.
    @Column(name = "submitted_by", nullable = false, updatable = false)
    private Long submittedBy;

    // EN: Account that approved or rejected the request.
    // VI: Tài khoản phê duyệt hoặc từ chối yêu cầu.
    @Column(name = "reviewed_by")
    private Long reviewedBy;

    // EN: Actual time of the approval/rejection decision.
    // VI: Thời điểm thực tế đưa ra quyết định duyệt/từ chối.
    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    // EN: Required when status becomes REJECTED.
    // VI: Bắt buộc khi trạng thái chuyển thành REJECTED.
    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    // EN: First valid date after approval, inclusive.
    // VI: Ngày bắt đầu hiệu lực sau phê duyệt, có tính ngày này.
    @Column(name = "effective_from")
    private LocalDate effectiveFrom;

    // EN: First date registration is no longer valid, exclusive end.
    //     Null means no end has been recorded.
    // VI: Ngày đầu tiên đăng ký hết hiệu lực, không tính ngày này.
    //     Null nghĩa là chưa ghi nhận ngày kết thúc.
    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    // EN: Account that cancelled the registration.
    // VI: Tài khoản hủy đăng ký.
    @Column(name = "cancelled_by")
    private Long cancelledBy;

    // EN: Actual time cancellation was recorded.
    // VI: Thời điểm thực tế ghi nhận việc hủy.
    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    // EN: Explanation for cancellation.
    // VI: Lý do hủy đăng ký.
    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;
}