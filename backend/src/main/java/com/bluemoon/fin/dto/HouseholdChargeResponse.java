package com.bluemoon.fin.dto;

import com.bluemoon.fin.entity.CalculationMethod;
import com.bluemoon.fin.entity.ChargeStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HouseholdChargeResponse {
    private Long id;
    private Long collectionPeriodId;
    private String collectionPeriodCode;
    private String collectionPeriodName;
    private Long feeTypeId;
    private String feeTypeCode;
    private String feeTypeName;
    private boolean mandatory;
    private LocalDate dueDate;
    private Long householdId;
    private String householdCode;
    private Long unitId;
    private String unitCode;
    private String unitType;
    private Long feePolicyId;
    private CalculationMethod calculationMethod;
    private BigDecimal unitPriceSnapshot;
    private BigDecimal areaM2Snapshot;
    private BigDecimal quantitySnapshot;
    private List<ParkingChargeLineResponse> parkingItems;
    private BigDecimal amountDue;
    private BigDecimal amountPaid;
    private BigDecimal overpaidAmount;
    private BigDecimal remainingAmount;
    private ChargeStatus status;
    private String note;
    private Long version;
    private String createdBy;
    private Instant createdAt;
    private Instant updatedAt;
}
