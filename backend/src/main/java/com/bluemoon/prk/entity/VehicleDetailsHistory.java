package com.bluemoon.prk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * EN: Historical snapshot of vehicle details.
 *     Supports retrieving vehicle information at a billing cutoff
 *     for UC-PRK-004 and BR-PRK-004/005.
 *
 * VI: Bản chụp lịch sử thông tin phương tiện.
 *     Hỗ trợ truy xuất thông tin xe tại ngày chốt kỳ thu
 *     cho UC-PRK-004 và BR-PRK-004/005.
 *
 * EN: Save a complete snapshot when a vehicle is created and whenever
 *     its descriptive details change. Status changes are stored
 *     separately in PrkStatusHistory.
 *
 * VI: Lưu đầy đủ thông tin khi tạo xe và khi thông tin mô tả thay đổi.
 *     Thay đổi trạng thái được lưu riêng trong PrkStatusHistory.
 *
 * EN: This is an append-only design. Hibernate ignores normal updates
 *     to this entity, but services/repositories must also forbid deletion.
 *
 * VI: Thiết kế này chỉ thêm bản ghi mới. Hibernate bỏ qua cập nhật
 *     thông thường, nhưng service/repository vẫn phải cấm xóa.
 */
@Entity
@Table(
        name = "prk_vehicle_details_histories",
        indexes = {
                @Index(
                        name = "idx_prk_vehicle_details_as_of",
                        columnList = "vehicle_id,effective_on,id"
                )
        }
)
@EntityListeners(AuditingEntityListener.class)
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VehicleDetailsHistory {

    // EN: Database-generated history ID.
    // VI: ID lịch sử do CSDL tự sinh.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // EN: Vehicle whose details are preserved.
    // VI: Phương tiện được lưu lịch sử thông tin.
    @Column(name = "vehicle_id", nullable = false, updatable = false)
    private Long vehicleId;

    // EN: Apartment associated with the vehicle at the effective date.
    // VI: Căn hộ gắn với phương tiện tại ngày hiệu lực.
    @Column(name = "unit_id", nullable = false, updatable = false)
    private Long unitId;

    // EN: Normalized plate number at the effective date.
    // VI: Biển số đã chuẩn hóa tại ngày hiệu lực.
    @Column(
            name = "plate_number",
            nullable = false,
            updatable = false,
            length = 20
    )
    private String plateNumber;

    // EN: Vehicle type code at the effective date.
    //     Use the same catalogue codes as Vehicle and FIN.
    // VI: Mã loại xe tại ngày hiệu lực.
    //     Sử dụng cùng mã danh mục với Vehicle và FIN.
    @Column(
            name = "vehicle_type_code",
            nullable = false,
            updatable = false,
            length = 30
    )
    private String vehicleTypeCode;

    // EN: Optional brand snapshot.
    // VI: Hãng xe tại thời điểm hiệu lực, không bắt buộc.
    @Column(name = "brand", updatable = false, length = 100)
    private String brand;

    // EN: Optional color snapshot.
    // VI: Màu xe tại thời điểm hiệu lực, không bắt buộc.
    @Column(name = "color", updatable = false, length = 50)
    private String color;

    /**
     * EN: First date this snapshot applies, inclusive.
     *     For a cutoff, select the latest effectiveOn <= cutoff.
     *     For equal dates, use the highest ID.
     *
     * VI: Ngày đầu tiên bản chụp có hiệu lực, có tính ngày này.
     *     Tại ngày chốt, lấy effectiveOn gần nhất <= ngày chốt.
     *     Nếu cùng ngày, lấy bản ghi có ID lớn nhất.
     */
    @Column(name = "effective_on", nullable = false, updatable = false)
    private LocalDate effectiveOn;

    // EN: Account that recorded the change; obtained from authentication.
    // VI: Tài khoản ghi nhận thay đổi; lấy từ thông tin xác thực.
    @Column(name = "changed_by", nullable = false, updatable = false)
    private Long changedBy;

    // EN: Username snapshot for traceability after account changes.
    // VI: Lưu tên đăng nhập để truy vết sau khi tài khoản thay đổi.
    @Column(
            name = "changed_by_username",
            nullable = false,
            updatable = false,
            length = 50
    )
    private String changedByUsername;

    // EN: Optional explanation; the SRS does not require it for every edit.
    // VI: Giải thích tùy chọn; SRS không bắt buộc cho mọi lần chỉnh sửa.
    @Column(name = "reason", updatable = false, length = 500)
    private String reason;

    // EN: Actual recording time, supplied by Spring Data auditing.
    // VI: Thời điểm ghi nhận thực tế, do Spring Data auditing cung cấp.
    @CreatedDate
    @Column(name = "recorded_at", nullable = false, updatable = false)
    private LocalDateTime recordedAt;

    /**
     * EN: Builder accepts snapshot data only.
     *     ID and recording time are assigned automatically.
     *
     * VI: Builder chỉ nhận dữ liệu bản chụp.
     *     ID và thời điểm ghi nhận được tự động gán.
     */
    @Builder
    public VehicleDetailsHistory(
            Long vehicleId,
            Long unitId,
            String plateNumber,
            String vehicleTypeCode,
            String brand,
            String color,
            LocalDate effectiveOn,
            Long changedBy,
            String changedByUsername,
            String reason
    ) {
        this.vehicleId = vehicleId;
        this.unitId = unitId;
        this.plateNumber = plateNumber;
        this.vehicleTypeCode = vehicleTypeCode;
        this.brand = brand;
        this.color = color;
        this.effectiveOn = effectiveOn;
        this.changedBy = changedBy;
        this.changedByUsername = changedByUsername;
        this.reason = reason;
    }
}