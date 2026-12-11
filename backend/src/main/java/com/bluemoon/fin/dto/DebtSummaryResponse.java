package com.bluemoon.fin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Tổng hợp công nợ theo điều kiện lọc (UC-FIN-007).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DebtSummaryResponse {
    private int totalCharges;
    private int unpaidCount;
    private int partialCount;
    private int paidCount;
    private BigDecimal totalAmountDue;
    private BigDecimal totalAmountPaid;
    private BigDecimal totalRemainingAmount;
    private BigDecimal totalOverpaidAmount;
    private List<HouseholdChargeResponse> items;
}
