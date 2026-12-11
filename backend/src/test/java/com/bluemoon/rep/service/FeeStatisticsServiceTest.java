package com.bluemoon.rep.service;

import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.FinanceStatisticsQueryProvider;
import com.bluemoon.common.integration.FinanceStatisticsQueryProvider.ChargeStatRow;
import com.bluemoon.common.integration.FinanceStatisticsQueryProvider.PeriodInfo;
import com.bluemoon.common.integration.FinanceStatisticsQueryProvider.StatisticsSnapshot;
import com.bluemoon.rep.dto.FeeStatisticsResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – FeeStatisticsService (UC-REP-001)")
class FeeStatisticsServiceTest {

    @Mock FinanceStatisticsQueryProvider financeStatisticsQueryProvider;
    @Mock AuditLogger auditLogger;

    @InjectMocks FeeStatisticsService feeStatisticsService;

    @Test
    @DisplayName("UC-REP-001: Tổng hợp phải thu, đã thu, còn nợ, số hộ theo trạng thái và tỷ lệ thu 1 chữ số thập phân")
    void getStatistics_aggregatesAndCalculatesRate() {
        PeriodInfo period = new PeriodInfo(10L, "MGMT-2026-11", "Phí quản lý T11/2026",
                1L, "MGMT", "Phí quản lý", true,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 10));

        List<ChargeStatRow> rows = List.of(
                new ChargeStatRow(1L, 10L, "MGMT-2026-11", 1L, "MGMT", "Phí quản lý", true,
                        101L, "HH-A101", 1L, "A101",
                        new BigDecimal("600000.00"), new BigDecimal("600000.00"), BigDecimal.ZERO, BigDecimal.ZERO, "PAID"),
                new ChargeStatRow(2L, 10L, "MGMT-2026-11", 1L, "MGMT", "Phí quản lý", true,
                        102L, "HH-A102", 2L, "A102",
                        new BigDecimal("600000.00"), new BigDecimal("400000.00"), new BigDecimal("200000.00"), BigDecimal.ZERO, "PARTIAL"),
                new ChargeStatRow(3L, 10L, "MGMT-2026-11", 1L, "MGMT", "Phí quản lý", true,
                        103L, "HH-A103", 3L, "A103",
                        new BigDecimal("600000.00"), BigDecimal.ZERO, new BigDecimal("600000.00"), BigDecimal.ZERO, "UNPAID")
        );

        when(financeStatisticsQueryProvider.queryChargesForStatistics(10L, null, null, null))
                .thenReturn(new StatisticsSnapshot(period, rows));

        FeeStatisticsResponse res = feeStatisticsService.getStatistics(10L, null, null, null, null);

        assertThat(res.getTotalAmountDue()).isEqualByComparingTo("1800000.00");
        assertThat(res.getTotalAmountPaid()).isEqualByComparingTo("1000000.00");
        assertThat(res.getTotalRemainingDebt()).isEqualByComparingTo("800000.00");
        assertThat(res.getTotalHouseholds()).isEqualTo(3);
        assertThat(res.getPaidHouseholds()).isEqualTo(1);
        assertThat(res.getPartialHouseholds()).isEqualTo(1);
        assertThat(res.getUnpaidHouseholds()).isEqualTo(1);
        // 1,000,000 / 1,800,000 = 55.555... -> 55.6%
        assertThat(res.getCollectionRatePercent()).isEqualByComparingTo("55.6");
        assertThat(res.getByFeeType()).hasSize(1);
        assertThat(res.getHouseholds()).hasSize(3);
        assertThat(res.getNotice()).isNull();
    }

    @Test
    @DisplayName("UC-REP-001 3.1: Không có dữ liệu trả về tổng 0 và thông báo rõ ràng")
    void getStatistics_empty_returnsZerosAndNotice() {
        when(financeStatisticsQueryProvider.queryChargesForStatistics(null, null, null, null))
                .thenReturn(new StatisticsSnapshot(null, List.of()));

        FeeStatisticsResponse res = feeStatisticsService.getStatistics(null, null, null, null, null);

        assertThat(res.getTotalHouseholds()).isZero();
        assertThat(res.getTotalAmountDue()).isEqualByComparingTo("0");
        assertThat(res.getCollectionRatePercent()).isEqualByComparingTo("0.0");
        assertThat(res.getNotice()).contains("Không có dữ liệu");
    }

    @Test
    @DisplayName("UC-REP-001 2.1: Phạm vi ngày không hợp lệ (fromDate > toDate) bị từ chối")
    void getStatistics_invalidDateRange_rejected() {
        assertThatThrownBy(() -> feeStatisticsService.getStatistics(
                null, null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 1), null))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("Từ ngày");
    }

    @Test
    @DisplayName("UC-REP-001 LC1 & BR-REP-002: Xuất CSV tạo file UTF-8 BOM và ghi Audit Log")
    void exportStatisticsCsv_generatesCsvAndLogsAudit() {
        when(financeStatisticsQueryProvider.queryChargesForStatistics(10L, null, null, null))
                .thenReturn(new StatisticsSnapshot(null, List.of(
                        new ChargeStatRow(1L, 10L, "MGMT-2026-11", 1L, "MGMT", "Phí quản lý", true,
                                101L, "HH-A101", 1L, "A101",
                                new BigDecimal("500000.00"), new BigDecimal("500000.00"), BigDecimal.ZERO, BigDecimal.ZERO, "PAID")
                )));

        byte[] csvBytes = feeStatisticsService.exportStatisticsCsv(
                10L, null, null, null, null, 2L, "acc1", "ACCOUNTANT", "127.0.0.1");

        String csv = new String(csvBytes, StandardCharsets.UTF_8);
        assertThat(csv).startsWith("\uFEFF");
        assertThat(csv).contains("HH-A101");
        assertThat(csv).contains("100.0");
        verify(auditLogger).log(any());
    }
}
