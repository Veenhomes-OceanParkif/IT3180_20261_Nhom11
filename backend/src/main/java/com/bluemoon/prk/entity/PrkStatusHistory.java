package com.bluemoon.prk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Immutable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * EN: Append-only status history for PRK objects.
 * VI: Lịch sử trạng thái PRK chỉ được thêm mới.
 *
 * EN: Services must insert history in the same transaction as the change.
 * VI: Service phải ghi lịch sử trong cùng transaction với thay đổi nghiệp vụ.
 *
 * EN: Immutable prevents normal Hibernate updates, not deletion.
 *     Repository/service rules must also prohibit deleting history.
 * VI: Immutable ngăn cập nhật thông thường qua Hibernate, không ngăn xóa.
 *     Repository/service phải cấm xóa lịch sử.
 */
@Entity
@Table(
        name = "prk_status_histories",
        indexes = {
                @Index(
                        name = "idx_prk_history_target",
                        columnList = "target_type,target_id,effective_on"
                ),
                @Index(
                        name = "idx_prk_history_vehicle",
                        columnList = "vehicle_id,effective_on"
                )
        }
)
@EntityListeners(AuditingEntityListener.class)
@Immutable
@Getter
@Setter
@NoArgsConstructor
public class PrkStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // EN: Identifies whether targetId is a vehicle, registration or card ID.
    // VI: Xác định targetId là ID phương tiện, đăng ký hay thẻ xe.
    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, updatable = false, length = 30)
    private PrkHistoryTarget targetType;

    // EN: ID of the object whose status changed.
    // VI: ID đối tượng có trạng thái thay đổi.
    @Column(name = "target_id", nullable = false, updatable = false)
    private Long targetId;

    // EN: Related vehicle, allowing a combined vehicle timeline.
    // VI: Phương tiện liên quan, hỗ trợ xem lịch sử tổng hợp theo xe.
    @Column(name = "vehicle_id", nullable = false, updatable = false)
    private Long vehicleId;

    // EN: Previous status; null for the first creation event.
    // VI: Trạng thái trước đó; null cho sự kiện tạo mới đầu tiên.
    @Column(name = "previous_status", updatable = false, length = 20)
    private String previousStatus;

    // EN: New status; service validates it against the target's enum.
    // VI: Trạng thái mới; service kiểm tra theo enum của loại đối tượng.
    @Column(name = "new_status", nullable = false, updatable = false, length = 20)
    private String newStatus;

    // EN: Business-effective date; may differ from the recording date.
    // VI: Ngày hiệu lực nghiệp vụ; có thể khác ngày nhập dữ liệu.
    @Column(name = "effective_on", nullable = false, updatable = false)
    private LocalDate effectiveOn;

    // EN: Explanation, for example rejection, cancellation or loss.
    // VI: Lý do thay đổi, ví dụ từ chối, hủy hoặc báo mất.
    @Column(name = "reason", updatable = false, length = 500)
    private String reason;

    // EN: Actor ID comes from the authenticated principal.
    // VI: ID người thực hiện lấy từ thông tin đăng nhập đã xác thực.
    @Column(name = "changed_by", nullable = false, updatable = false)
    private Long changedBy;

    // EN: Preserve the username as it was when the event was recorded.
    // VI: Lưu tên đăng nhập tại thời điểm ghi nhận sự kiện.
    @Column(name = "changed_by_username", nullable = false,
            updatable = false, length = 50)
    private String changedByUsername;

    // EN: Actual recording timestamp, automatically assigned.
    // VI: Thời điểm ghi nhận thực tế, được tự động gán.
    @CreatedDate
    @Column(name = "recorded_at", nullable = false, updatable = false)
    private LocalDateTime recordedAt;
}