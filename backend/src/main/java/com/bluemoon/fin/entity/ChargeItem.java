package com.bluemoon.fin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Dòng chi tiết của một Household Charge theo từng phương tiện (phí gửi xe, PER_VEHICLE) – UC-FIN-004 LC1.
 * Lưu snapshot biển số, loại xe và đơn giá tại thời điểm sinh nghĩa vụ nên không đổi khi dữ liệu xe thay đổi (BR-FIN-005).
 */
@Entity
@Table(name = "charge_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChargeItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "charge_id", nullable = false)
    private Long chargeId;

    @Column(name = "vehicle_id", nullable = false)
    private Long vehicleId;

    @Column(name = "registration_id")
    private Long registrationId;

    @Column(name = "fee_policy_id")
    private Long feePolicyId;

    @Column(name = "plate_number", nullable = false, length = 20)
    private String plateNumber;

    @Column(name = "vehicle_type_code", nullable = false, length = 30)
    private String vehicleTypeCode;

    @Column(name = "unit_price_snapshot", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPriceSnapshot;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }
}
