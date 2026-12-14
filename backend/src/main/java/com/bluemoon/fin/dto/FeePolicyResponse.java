package com.bluemoon.fin.dto;

import com.bluemoon.fin.entity.*;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FeePolicyResponse {

    private Long id;
    private Long feeTypeId;
    private String feeTypeCode;
    private String feeTypeName;
    private FeeCategory feeCategory;
    private CalculationMethod calculationMethod;
    private BigDecimal unitPrice;
    private BillingCycle billingCycle;
    private ApplicableUnitType unitType;
    private ParkingVehicleType vehicleTypeCode;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private boolean currentlyEffective;
    private String note;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String notice;
}
