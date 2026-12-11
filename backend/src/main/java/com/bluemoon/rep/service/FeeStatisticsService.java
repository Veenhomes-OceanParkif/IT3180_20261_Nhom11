package com.bluemoon.rep.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.FinanceStatisticsQueryProvider;
import com.bluemoon.common.integration.FinanceStatisticsQueryProvider.ChargeStatRow;
import com.bluemoon.common.integration.FinanceStatisticsQueryProvider.PeriodInfo;
import com.bluemoon.common.integration.FinanceStatisticsQueryProvider.StatisticsSnapshot;
import com.bluemoon.rep.dto.FeeStatisticsResponse;
import com.bluemoon.rep.dto.FeeStatisticsResponse.FeeTypeBreakdown;
import com.bluemoon.rep.dto.FeeStatisticsResponse.HouseholdStatItem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Nghiệp vụ Thống kê thu phí cơ bản – UC-REP-001 (Sprint 2, FR-REP-001, BR-REP-001..003).
 * Chỉ đọc dữ liệu qua {@link FinanceStatisticsQueryProvider}; xuất file ghi Audit Log.
 */
@Service
@RequiredArgsConstructor
public class FeeStatisticsService {

    private static final Set<String> VALID_STATUSES = Set.of("PAID", "PARTIAL", "UNPAID");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final FinanceStatisticsQueryProvider financeStatisticsQueryProvider;
    private final AuditLogger auditLogger;

    @Transactional(readOnly = true)
    public FeeStatisticsResponse getStatistics(Long collectionPeriodId,
                                               Long feeTypeId,
                                               LocalDate fromDate,
                                               LocalDate toDate,
                                               String statusFilter) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw BlueMoonException.badRequest("Phạm vi thời gian không hợp lệ: Từ ngày không được sau Đến ngày");
        }

        String normalizedStatus = normalizeStatusFilter(statusFilter);

        StatisticsSnapshot snapshot = financeStatisticsQueryProvider.queryChargesForStatistics(
                collectionPeriodId, feeTypeId, fromDate, toDate);

        PeriodInfo period = snapshot.period();
        List<ChargeStatRow> rows = snapshot.rows() != null ? snapshot.rows() : List.of();

        BigDecimal totalDue = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalRemaining = BigDecimal.ZERO;
        BigDecimal totalOverpaid = BigDecimal.ZERO;
        BigDecimal donationCollected = BigDecimal.ZERO;

        int paidCount = 0;
        int unpaidCount = 0;
        int partialCount = 0;

        for (ChargeStatRow r : rows) {
            totalDue = totalDue.add(r.amountDue());
            totalPaid = totalPaid.add(r.amountPaid());
            totalRemaining = totalRemaining.add(r.remainingDebt());
            totalOverpaid = totalOverpaid.add(r.overpaidAmount());
            if (!r.mandatory()) {
                donationCollected = donationCollected.add(r.amountPaid()).add(r.overpaidAmount());
            }
            switch (r.status()) {
                case "PAID" -> paidCount++;
                case "PARTIAL" -> partialCount++;
                case "UNPAID" -> unpaidCount++;
                default -> { }
            }
        }

        BigDecimal ratePercent = calculateRatePercent(totalPaid, totalDue);

        // Phân nhóm theo loại khoản thu (phục vụ bảng & biểu đồ)
        Map<Long, List<ChargeStatRow>> grouped = rows.stream()
                .collect(Collectors.groupingBy(ChargeStatRow::feeTypeId, LinkedHashMap::new, Collectors.toList()));

        List<FeeTypeBreakdown> breakdowns = grouped.entrySet().stream()
                .map(entry -> buildBreakdown(entry.getKey(), entry.getValue()))
                .toList();

        // Danh sách hộ chi tiết (có thể lọc theo trạng thái PAID / PARTIAL / UNPAID)
        List<HouseholdStatItem> householdItems = rows.stream()
                .filter(r -> normalizedStatus == null || normalizedStatus.equals(r.status()))
                .map(r -> HouseholdStatItem.builder()
                        .chargeId(r.chargeId())
                        .collectionPeriodCode(r.collectionPeriodCode())
                        .feeTypeCode(r.feeTypeCode())
                        .feeTypeName(r.feeTypeName())
                        .unitId(r.unitId())
                        .unitCode(r.unitCode())
                        .householdId(r.householdId())
                        .householdCode(r.householdCode())
                        .amountDue(r.amountDue())
                        .amountPaid(r.amountPaid())
                        .remainingDebt(r.remainingDebt())
                        .overpaidAmount(r.overpaidAmount())
                        .status(r.status())
                        .build())
                .toList();

        String notice = rows.isEmpty()
                ? "Không có dữ liệu thu phí trong phạm vi đã chọn."
                : null;

        return FeeStatisticsResponse.builder()
                .collectionPeriodId(period != null ? period.id() : collectionPeriodId)
                .collectionPeriodCode(period != null ? period.code() : null)
                .collectionPeriodName(period != null ? period.name() : null)
                .totalAmountDue(totalDue)
                .totalAmountPaid(totalPaid)
                .totalRemainingDebt(totalRemaining)
                .totalOverpaidAmount(totalOverpaid)
                .donationTotalCollected(donationCollected)
                .totalHouseholds(rows.size())
                .paidHouseholds(paidCount)
                .unpaidHouseholds(unpaidCount)
                .partialHouseholds(partialCount)
                .collectionRatePercent(ratePercent)
                .byFeeType(breakdowns)
                .households(householdItems)
                .notice(notice)
                .build();
    }

    /**
     * UC-REP-001 LC1 & BR-REP-002: Xuất bảng thống kê thu phí (CSV/Excel UTF-8 BOM) kèm ghi Audit Log.
     */
    @Transactional
    public byte[] exportStatisticsCsv(Long collectionPeriodId,
                                      Long feeTypeId,
                                      LocalDate fromDate,
                                      LocalDate toDate,
                                      String statusFilter,
                                      Long actorId, String actorUsername, String actorRole, String clientIp) {
        FeeStatisticsResponse stats = getStatistics(collectionPeriodId, feeTypeId, fromDate, toDate, statusFilter);

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // UTF-8 BOM cho Excel
        sb.append("Bao cao thong ke thu phi co ban (UC-REP-001)\n");
        sb.append(String.format("Ky thu,%s\n", stats.getCollectionPeriodCode() != null ? stats.getCollectionPeriodCode() : "Tat ca"));
        sb.append(String.format("Tong phai thu,%s\n", stats.getTotalAmountDue().toPlainString()));
        sb.append(String.format("Tong da thu,%s\n", stats.getTotalAmountPaid().toPlainString()));
        sb.append(String.format("Tong con no,%s\n", stats.getTotalRemainingDebt().toPlainString()));
        sb.append(String.format("Tong quyen gop tu nguyen,%s\n", stats.getDonationTotalCollected().toPlainString()));
        sb.append(String.format("Ty le thu (%%),%s\n", stats.getCollectionRatePercent().toPlainString()));
        sb.append(String.format("So ho (Tong / Da dong / Con thieu / Chua dong),%d / %d / %d / %d\n\n",
                stats.getTotalHouseholds(), stats.getPaidHouseholds(),
                stats.getPartialHouseholds(), stats.getUnpaidHouseholds()));

        sb.append("Ky thu,Khoan thu,Can ho,Ma ho,Phai thu,Da thu,Con no,Thanh toan vuot,Trang thai\n");
        for (HouseholdStatItem item : stats.getHouseholds()) {
            sb.append(String.format("%s,\"%s\",%s,%s,%s,%s,%s,%s,%s\n",
                    nullSafe(item.getCollectionPeriodCode()),
                    nullSafe(item.getFeeTypeName()).replace("\"", "\"\""),
                    nullSafe(item.getUnitCode()),
                    nullSafe(item.getHouseholdCode()),
                    item.getAmountDue().toPlainString(),
                    item.getAmountPaid().toPlainString(),
                    item.getRemainingDebt().toPlainString(),
                    item.getOverpaidAmount().toPlainString(),
                    nullSafe(item.getStatus())));
        }

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.REP_FEE_STATISTICS_EXPORTED)
                .targetType(AuditTargetType.REPORT)
                .targetId(collectionPeriodId != null ? "PERIOD-" + collectionPeriodId : "ALL")
                .details(String.format("Xuất báo cáo thống kê thu phí: periodId=%s, feeTypeId=%s, rows=%d, rate=%s%%",
                        collectionPeriodId, feeTypeId, stats.getHouseholds().size(),
                        stats.getCollectionRatePercent().toPlainString()))
                .clientIp(clientIp)
                .build());

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private FeeTypeBreakdown buildBreakdown(Long feeTypeId, List<ChargeStatRow> rows) {
        ChargeStatRow first = rows.get(0);
        BigDecimal due = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal rem = BigDecimal.ZERO;
        int paidCnt = 0;
        int unpaidCnt = 0;
        int partialCnt = 0;

        for (ChargeStatRow r : rows) {
            due = due.add(r.amountDue());
            paid = paid.add(r.amountPaid());
            rem = rem.add(r.remainingDebt());
            switch (r.status()) {
                case "PAID" -> paidCnt++;
                case "PARTIAL" -> partialCnt++;
                case "UNPAID" -> unpaidCnt++;
                default -> { }
            }
        }

        return FeeTypeBreakdown.builder()
                .feeTypeId(feeTypeId)
                .feeTypeCode(first.feeTypeCode())
                .feeTypeName(first.feeTypeName())
                .mandatory(first.mandatory())
                .totalHouseholds(rows.size())
                .paidHouseholds(paidCnt)
                .unpaidHouseholds(unpaidCnt)
                .partialHouseholds(partialCnt)
                .totalAmountDue(due)
                .totalAmountPaid(paid)
                .totalRemainingDebt(rem)
                .collectionRatePercent(calculateRatePercent(paid, due))
                .build();
    }

    private BigDecimal calculateRatePercent(BigDecimal totalPaid, BigDecimal totalDue) {
        if (totalDue == null || totalDue.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return totalPaid.multiply(ONE_HUNDRED).divide(totalDue, 1, RoundingMode.HALF_UP);
    }

    private String normalizeStatusFilter(String statusFilter) {
        if (statusFilter == null || statusFilter.isBlank()) {
            return null;
        }
        String upper = statusFilter.trim().toUpperCase();
        if (!VALID_STATUSES.contains(upper)) {
            throw BlueMoonException.badRequest("Trạng thái lọc không hợp lệ (chỉ chấp nhận PAID, PARTIAL hoặc UNPAID)");
        }
        return upper;
    }

    private String nullSafe(String s) {
        return s != null ? s : "";
    }
}
