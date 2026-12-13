package com.bluemoon.fin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.*;
import java.math.BigDecimal;

/** One vehicle's charge snapshot. Never recompute an existing charge from live PRK data. */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ParkingChargeItem {
    @Column(name = "vehicle_id", nullable = false)
    private Long vehicleId;
    @Column(name = "registration_id", nullable = false)
    private Long registrationId;
    @Column(name = "plate_number", nullable = false, length = 20)
    private String plateNumber;
    @Column(name = "vehicle_type_code", nullable = false, length = 30)
    private String vehicleTypeCode;
    @Column(name = "fee_policy_id", nullable = false)
    private Long feePolicyId;
    @Column(name = "unit_price_snapshot", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPriceSnapshot;
    @Column(name = "amount_due", nullable = false, precision = 15, scale = 2)
    private BigDecimal amountDue;
}
