package com.bluemoon.prk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import java.util.Locale;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * EN: Internal vehicle information — UC-PRK-001.
 * VI: Thông tin phương tiện nội bộ — UC-PRK-001.
 *
 * EN: Keep inactive records; do not physically delete vehicle history.
 * VI: Giữ lại xe ngừng hoạt động; không xóa vật lý lịch sử phương tiện.
 */
@Entity
@Table(
        name = "prk_vehicles",
        uniqueConstraints = @UniqueConstraint(name = "uk_prk_active_plate", columnNames = "active_plate_key"),
        indexes = {
                @Index(name = "idx_prk_vehicle_unit", columnList = "unit_id"),
                @Index(name = "idx_prk_vehicle_plate", columnList = "plate_number"),
                @Index(name = "idx_prk_vehicle_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Vehicle extends PrkBaseEntity {

    // EN: Apartment ID; validate through HouseholdQueryService.
    // VI: ID căn hộ; kiểm tra thông qua HouseholdQueryService.
    @Column(name = "unit_id", nullable = false)
    private Long unitId;

    // EN: Normalized plate number; normalization belongs in the service.
    // VI: Biển số đã chuẩn hóa; việc chuẩn hóa thực hiện ở service.
    //
    // EN: Not globally unique: uniqueness among active vehicles needs
    //     a dedicated database constraint and service validation.
    // VI: Không unique toàn bộ: biển số xe đang hoạt động cần
    //     ràng buộc CSDL riêng và kiểm tra tại service.
    @Column(name = "plate_number", nullable = false, length = 20)
    private String plateNumber;

    // EN: Shared code agreed with FIN, for example MOTORCYCLE or CAR.
    // VI: Mã loại xe thống nhất với FIN, ví dụ MOTORCYCLE hoặc CAR.
    @Column(name = "vehicle_type_code", nullable = false, length = 30)
    private String vehicleTypeCode;

    // EN: Optional manufacturer/brand.
    // VI: Hãng xe, không bắt buộc.
    @Column(name = "brand", length = 100)
    private String brand;

    // EN: Optional vehicle color.
    // VI: Màu xe, không bắt buộc.
    @Column(name = "color", length = 50)
    private String color;

    // EN: Current operational status; historical billing uses history.
    // VI: Trạng thái hiện tại; tính phí quá khứ phải sử dụng lịch sử.
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private VehicleStatus status = VehicleStatus.INACTIVE;

    // NULL for inactive vehicles; unique for active vehicles only.
    // Works with H2 and MySQL and protects concurrent registrations/edits.
    @Setter(AccessLevel.NONE)
    @Column(name = "active_plate_key", length = 20)
    private String activePlateKey;

    @PrePersist
    @PreUpdate
    private void syncActivePlateKey() {
        activePlateKey = status == VehicleStatus.ACTIVE && plateNumber != null
                ? plateNumber.toUpperCase(Locale.ROOT).replaceAll("[\\s.\\-]", "")
                : null;
    }
}