package com.bluemoon.common.integration;

import java.math.BigDecimal;
import java.util.List;

/**
 * Bean mặc định trả về trạng thái chờ kết nối khi phân hệ FIN chưa triển khai bảng nghĩa vụ thu (HouseholdCharge).
 */
public class DefaultFinanceSummaryQueryProvider implements FinanceSummaryQueryProvider {

    @Override
    public FinanceDebtSummary getDebtSummary(Long unitId, Long householdId) {
        return new FinanceDebtSummary(
                false,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                List.of(),
                "Dữ liệu công nợ chi tiết từ phân hệ Thu phí (FIN) chưa được kết nối"
        );
    }
}
