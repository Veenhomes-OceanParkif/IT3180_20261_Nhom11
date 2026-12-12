package com.bluemoon.rep.export;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.rep.dto.FeeStatisticsResponse;
import com.bluemoon.rep.dto.FeeStatisticsResponse.HouseholdStatItem;
import com.bluemoon.rep.service.FeeStatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

/** Báo cáo thống kê thu phí (UC-REP-001) cung cấp cho bộ xuất theo biểu mẫu UC-REP-004. */
@Component
@RequiredArgsConstructor
public class FeeStatisticsReportProvider implements ReportProvider {

    public static final String TYPE = "FEE_STATISTICS";

    private final FeeStatisticsService feeStatisticsService;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "Thống kê thu phí";
    }

    @Override
    public Set<String> allowedRoles() {
        return Set.of("ADMIN", "ACCOUNTANT");
    }

    @Override
    public List<String> paramKeys() {
        return List.of("collectionPeriodId", "feeTypeId", "fromDate", "toDate", "status");
    }

    @Override
    public ReportTable build(Map<String, String> p, String actorRole) {
        FeeStatisticsResponse st = feeStatisticsService.getStatistics(
                longParam(p, "collectionPeriodId"), longParam(p, "feeTypeId"),
                dateParam(p, "fromDate"), dateParam(p, "toDate"), p.get("status"));

        List<ReportColumn> cols = List.of(
                ReportColumn.text("collectionPeriodCode", "Kỳ thu", 1.0),
                ReportColumn.text("feeTypeName", "Khoản thu", 1.8),
                ReportColumn.text("unitCode", "Căn hộ", 0.9),
                ReportColumn.text("householdCode", "Mã hộ", 1.3),
                ReportColumn.money("amountDue", "Phải thu", 1.2),
                ReportColumn.money("amountPaid", "Đã thu", 1.2),
                ReportColumn.money("remainingDebt", "Còn nợ", 1.2),
                ReportColumn.money("overpaidAmount", "Thanh toán vượt", 1.2),
                ReportColumn.text("status", "Trạng thái", 1.0));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (HouseholdStatItem h : st.getHouseholds()) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("collectionPeriodCode", h.getCollectionPeriodCode());
            r.put("feeTypeName", h.getFeeTypeName());
            r.put("unitCode", h.getUnitCode());
            r.put("householdCode", h.getHouseholdCode());
            r.put("amountDue", h.getAmountDue());
            r.put("amountPaid", h.getAmountPaid());
            r.put("remainingDebt", h.getRemainingDebt());
            r.put("overpaidAmount", h.getOverpaidAmount());
            r.put("status", h.getStatus());
            rows.add(r);
        }

        List<String> info = new ArrayList<>();
        info.add("Kỳ thu: " + (st.getCollectionPeriodCode() != null
                ? st.getCollectionPeriodCode() + " – " + st.getCollectionPeriodName() : "Tất cả kỳ"));
        if (p.get("status") != null && !p.get("status").isBlank()) info.add("Lọc trạng thái: " + p.get("status"));

        List<String> footer = List.of(
                "Tổng phải thu: " + ReportFormatter.money(st.getTotalAmountDue()) + " đ   |   Đã thu: "
                        + ReportFormatter.money(st.getTotalAmountPaid()) + " đ   |   Còn nợ: "
                        + ReportFormatter.money(st.getTotalRemainingDebt()) + " đ",
                "Số hộ: " + st.getTotalHouseholds() + " (đã đóng " + st.getPaidHouseholds() + ", còn thiếu "
                        + st.getPartialHouseholds() + ", chưa đóng " + st.getUnpaidHouseholds()
                        + ")   |   Tỷ lệ thu: " + st.getCollectionRatePercent() + "%");

        return new ReportTable("Thống kê thu phí cơ bản", info, cols, rows, footer);
    }

    private static Long longParam(Map<String, String> p, String key) {
        String v = p.get(key);
        if (v == null || v.isBlank()) return null;
        try {
            return Long.valueOf(v.trim());
        } catch (NumberFormatException e) {
            throw BlueMoonException.badRequest("Tham số " + key + " không hợp lệ");
        }
    }

    private static LocalDate dateParam(Map<String, String> p, String key) {
        String v = p.get(key);
        if (v == null || v.isBlank()) return null;
        try {
            return LocalDate.parse(v.trim());
        } catch (DateTimeParseException e) {
            throw BlueMoonException.badRequest("Tham số " + key + " phải có dạng yyyy-MM-dd");
        }
    }
}
