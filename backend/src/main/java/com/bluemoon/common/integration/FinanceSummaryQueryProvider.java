package com.bluemoon.common.integration;

import java.math.BigDecimal;
import java.util.List;

/**
 * Cổng truy vấn chỉ đọc tình hình công nợ của phân hệ FIN dành cho Tra cứu tổng hợp (UC-REP-002, BR-REP-001).
 * Khi phân hệ FIN hoàn thiện nghĩa vụ thu (HouseholdCharge), tạo một bean @Service triển khai interface này để ghi đè mặc định.
 */
public interface FinanceSummaryQueryProvider {

    record DebtLineItem(
            Long chargeId,
            String periodCode,
            String feeTypeCode,
            String feeTypeName,
            BigDecimal amountDue,
            BigDecimal amountPaid,
            BigDecimal outstandingDebt,
            String status
    ) {}

    record FinanceDebtSummary(
            boolean dataAvailable,
            BigDecimal totalAmountDue,
            BigDecimal totalAmountPaid,
            BigDecimal totalOutstandingDebt,
            List<DebtLineItem> items,
            String warning
    ) {}

    FinanceDebtSummary getDebtSummary(Long unitId, Long householdId);
}
