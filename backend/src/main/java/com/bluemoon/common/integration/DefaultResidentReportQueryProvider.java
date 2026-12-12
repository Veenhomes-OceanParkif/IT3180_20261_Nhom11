package com.bluemoon.common.integration;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Cài đặt mặc định khi phân hệ HOM chưa cung cấp bean {@link ResidentReportQueryProvider}.
 */
public class DefaultResidentReportQueryProvider implements ResidentReportQueryProvider {

    @Override
    public MonthlyResidencySnapshot queryMonthlySnapshot(YearMonth period) {
        LocalDate start = period.atDay(1);
        LocalDate end = period.atEndOfMonth();
        return new MonthlyResidencySnapshot(
                false,
                start,
                end,
                end,
                0,
                0,
                0,
                0,
                0,
                0,
                List.of(),
                List.of(),
                "Dữ liệu cư trú từ phân hệ Căn hộ & Cư dân (HOM) chưa được kết nối"
        );
    }
}
