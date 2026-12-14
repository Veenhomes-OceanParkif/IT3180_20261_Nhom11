package com.bluemoon.fin.entity;

import lombok.*;
import java.math.BigDecimal;

/** One vehicle's in-memory draft snapshot. Persisted through ChargeItemRepository. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ParkingChargeItem {
    private Long vehicleId;
    private Long registrationId;
    private String plateNumber;
    private String vehicleTypeCode;
    private Long feePolicyId;
    private BigDecimal unitPriceSnapshot;
    private BigDecimal amountDue;
}
