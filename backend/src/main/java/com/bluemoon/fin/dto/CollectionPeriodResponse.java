package com.bluemoon.fin.dto;

import com.bluemoon.fin.entity.CollectionPeriodStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CollectionPeriodResponse {
    private Long id;
    private Long feeTypeId;
    private String feeTypeCode;
    private String feeTypeName;
    private boolean mandatory;
    private String code;
    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDate dueDate;
    private CollectionPeriodStatus status;
    private BigDecimal defaultAmount;
    private String description;
    private String createdBy;
    private Instant createdAt;
    private Instant updatedAt;
}
