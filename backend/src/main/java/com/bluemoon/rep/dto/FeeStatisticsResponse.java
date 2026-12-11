package com.bluemoon.rep.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Kết quả Thống kê thu phí cơ bản – UC-REP-001 (Sprint 2, FR-REP-001).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeeStatisticsResponse {
    private Long collectionPeriodId;
    private String collectionPeriodCode;
    private String collectionPeriodName;

    private BigDecimal totalAmountDue;
    private BigDecimal totalAmountPaid;
    private BigDecimal totalRemainingDebt;
    private BigDecimal totalOverpaidAmount;
    private BigDecimal donationTotalCollected;

    private int totalHouseholds;
    private int paidHouseholds;
    private int unpaidHouseholds;
    private int partialHouseholds;

    /**
     * Tỷ lệ thu (%, 1 chữ số thập phân, ví dụ: 83.5).
     */
    private BigDecimal collectionRatePercent;

    private List<FeeTypeBreakdown> byFeeType;
    private List<HouseholdStatItem> households;
    private String notice;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FeeTypeBreakdown {
        private Long feeTypeId;
        private String feeTypeCode;
        private String feeTypeName;
        private boolean mandatory;
        private int totalHouseholds;
        private int paidHouseholds;
        private int unpaidHouseholds;
        private int partialHouseholds;
        private BigDecimal totalAmountDue;
        private BigDecimal totalAmountPaid;
        private BigDecimal totalRemainingDebt;
        private BigDecimal collectionRatePercent;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class HouseholdStatItem {
        private Long chargeId;
        private String collectionPeriodCode;
        private String feeTypeCode;
        private String feeTypeName;
        private Long unitId;
        private String unitCode;
        private Long householdId;
        private String householdCode;
        private BigDecimal amountDue;
        private BigDecimal amountPaid;
        private BigDecimal remainingDebt;
        private BigDecimal overpaidAmount;
        private String status;
    }
}
