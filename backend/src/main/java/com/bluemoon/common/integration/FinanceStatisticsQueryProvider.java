package com.bluemoon.common.integration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Cổng truy vấn chỉ đọc số liệu thu phí từ FIN phục vụ UC-REP-001 (Thống kê thu phí cơ bản).
 * Tuân thủ BR-REP-001: module REP không truy cập trực tiếp bảng/repository của FIN.
 */
public interface FinanceStatisticsQueryProvider {

    record PeriodInfo(
            Long id,
            String code,
            String name,
            Long feeTypeId,
            String feeTypeCode,
            String feeTypeName,
            boolean mandatory,
            LocalDate startDate,
            LocalDate endDate,
            LocalDate dueDate
    ) {}

    record ChargeStatRow(
            Long chargeId,
            Long collectionPeriodId,
            String collectionPeriodCode,
            Long feeTypeId,
            String feeTypeCode,
            String feeTypeName,
            boolean mandatory,
            Long householdId,
            String householdCode,
            Long unitId,
            String unitCode,
            BigDecimal amountDue,
            BigDecimal amountPaid,
            BigDecimal remainingDebt,
            BigDecimal overpaidAmount,
            String status
    ) {}

    record StatisticsSnapshot(
            PeriodInfo period,
            List<ChargeStatRow> rows
    ) {}

    /**
     * Lấy danh sách bản ghi nghĩa vụ thu (không bao gồm CANCELLED) phục vụ tổng hợp thống kê.
     */
    StatisticsSnapshot queryChargesForStatistics(Long collectionPeriodId,
                                                 Long feeTypeId,
                                                 LocalDate fromDate,
                                                 LocalDate toDate);
}
