package com.bluemoon.rep.export;

import com.bluemoon.rep.dto.ResidentMonthlyReportResponse;
import com.bluemoon.rep.dto.ResidentMonthlyReportResponse.MonthlyChangeItem;
import com.bluemoon.rep.service.ResidentReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Nguồn dữ liệu Danh sách biến động nhân khẩu trong tháng (UC-REP-003, UC-HOM-008 LC2) cho bộ xuất UC-REP-004.
 */
@Component
@RequiredArgsConstructor
public class ResidentChangesReportProvider implements ReportProvider {

    public static final String TYPE = "RESIDENT_CHANGES";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ResidentReportService residentReportService;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "Danh sách biến động nhân khẩu theo tháng";
    }

    @Override
    public Set<String> allowedRoles() {
        return Set.of("ADMIN", "RESIDENT_MANAGER");
    }

    @Override
    public List<String> paramKeys() {
        return List.of("period");
    }

    @Override
    public ReportTable build(Map<String, String> params, String actorRole) {
        String rawPeriod = params != null ? params.get("period") : null;
        String effectivePeriod = (rawPeriod == null || rawPeriod.isBlank())
                ? YearMonth.now().toString()
                : rawPeriod.trim();

        ResidentMonthlyReportResponse rep = residentReportService.generateReport(
                effectivePeriod, null, null, ResidentReportService.TYPE_CHANGES_ONLY, null, null, null);

        List<ReportColumn> cols = List.of(
                ReportColumn.text("occurredOn", "Ngày HL", 1.0),
                ReportColumn.text("eventTypeLabel", "Sự kiện", 1.6),
                ReportColumn.text("residentName", "Nhân khẩu", 1.6),
                ReportColumn.text("nationalId", "CCCD/CMND", 1.2).asSensitive(),
                ReportColumn.text("unitCode", "Căn hộ", 0.8),
                ReportColumn.text("householdCode", "Mã hộ", 1.0),
                ReportColumn.text("recordedBy", "Người ghi", 1.0)
        );

        List<Map<String, Object>> rows = new ArrayList<>();
        for (MonthlyChangeItem c : rep.getMonthlyChanges()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("occurredOn", c.getOccurredOn() != null ? c.getOccurredOn().format(DMY) : "");
            row.put("eventTypeLabel", c.getEventTypeLabel());
            row.put("residentName", c.getResidentName() != null ? c.getResidentName() : "");
            row.put("nationalId", c.getNationalId() != null ? c.getNationalId() : "");
            row.put("unitCode", c.getUnitCode() != null ? c.getUnitCode() : "");
            row.put("householdCode", c.getHouseholdCode() != null ? c.getHouseholdCode() : "");
            row.put("recordedBy", c.getRecordedBy() != null ? c.getRecordedBy() : "");
            rows.add(row);
        }

        List<String> info = List.of(
                "Kỳ báo cáo: " + rep.getPeriodDisplay()
                        + " (" + rep.getPeriodStart().format(DMY) + " – " + rep.getPeriodEnd().format(DMY) + ")",
                "Tổng số sự kiện biến động: " + rep.getChangeSummary().getTotalEvents()
        );

        List<String> footer = List.of(
                "Tổng hợp biến động: " + rep.getChangeSummary().getSummaryText(),
                "Hộ mới trong tháng: +" + rep.getNewHouseholdsInMonth()
                        + "   |   Hộ kết thúc cư trú: -" + rep.getEndedHouseholdsInMonth()
        );

        return new ReportTable("Danh sách biến động nhân khẩu tháng " + rep.getPeriodDisplay(), info, cols, rows, footer);
    }
}
