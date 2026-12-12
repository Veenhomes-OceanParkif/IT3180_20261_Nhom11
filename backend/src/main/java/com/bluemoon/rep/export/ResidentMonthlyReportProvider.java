package com.bluemoon.rep.export;

import com.bluemoon.rep.dto.ResidentMonthlyReportResponse;
import com.bluemoon.rep.dto.ResidentMonthlyReportResponse.ResidentReportItem;
import com.bluemoon.rep.service.ResidentReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Nguồn dữ liệu Báo cáo tổng hợp nhân khẩu theo tháng (UC-REP-003) cung cấp cho bộ xuất UC-REP-004.
 * Các cột ngày sinh và CCCD/CMND được đánh dấu nhạy cảm để tự động che ở Mẫu chung (UC-REP-004 LC1).
 */
@Component
@RequiredArgsConstructor
public class ResidentMonthlyReportProvider implements ReportProvider {

    public static final String TYPE = "RESIDENT_MONTHLY";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ResidentReportService residentReportService;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "Báo cáo tổng hợp nhân khẩu theo tháng";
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
                effectivePeriod, null, null, ResidentReportService.TYPE_FULL_SUMMARY, null, null, null);

        List<ReportColumn> cols = List.of(
                ReportColumn.text("unitCode", "Căn hộ", 0.8),
                ReportColumn.text("householdCode", "Mã hộ", 1.1),
                ReportColumn.text("fullName", "Họ và tên", 1.7),
                ReportColumn.text("dateOfBirth", "Ngày sinh", 1.0).asSensitive(),
                ReportColumn.integer("age", "Tuổi", 0.6),
                ReportColumn.text("ageGroup", "Nhóm tuổi", 1.2),
                ReportColumn.text("genderLabel", "Giới tính", 0.7),
                ReportColumn.text("nationalId", "CCCD/CMND", 1.2).asSensitive(),
                ReportColumn.text("relationshipToHead", "Quan hệ", 1.0),
                ReportColumn.text("residenceTypeLabel", "Cư trú", 1.0)
        );

        List<Map<String, Object>> rows = new ArrayList<>();
        for (ResidentReportItem r : rep.getResidents()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("unitCode", r.getUnitCode());
            row.put("householdCode", r.getHouseholdCode());
            row.put("fullName", r.getFullName());
            row.put("dateOfBirth", r.getDateOfBirth() != null ? r.getDateOfBirth().format(DMY) : "");
            row.put("age", r.getAge());
            row.put("ageGroup", r.getAgeGroup());
            row.put("genderLabel", r.getGenderLabel());
            row.put("nationalId", r.getNationalId() != null ? r.getNationalId() : "");
            row.put("relationshipToHead", r.getRelationshipToHead());
            row.put("residenceTypeLabel", r.getResidenceTypeLabel());
            rows.add(row);
        }

        List<String> info = List.of(
                "Kỳ báo cáo: " + rep.getPeriodDisplay()
                        + " (" + rep.getPeriodStart().format(DMY) + " – " + rep.getPeriodEnd().format(DMY) + ")",
                "Căn hộ đang ở / trống / tổng: " + rep.getOccupiedUnits() + " / "
                        + rep.getVacantUnits() + " / " + rep.getTotalActiveUnits()
                        + "   |   Hộ đang ở: " + rep.getTotalActiveHouseholds()
                        + " (mới: +" + rep.getNewHouseholdsInMonth() + ", kết thúc: -" + rep.getEndedHouseholdsInMonth() + ")"
        );

        List<String> footer = List.of(
                "Tổng nhân khẩu: " + rep.getTotalResidents()
                        + " (Nam: " + rep.getMaleCount() + ", Nữ: " + rep.getFemaleCount()
                        + ", Khác: " + rep.getOtherGenderCount() + ")"
                        + "   |   Trẻ em / Lao động / Cao tuổi: "
                        + rep.getChildrenCount() + " / " + rep.getWorkingAgeCount() + " / " + rep.getSeniorCount(),
                "Thường trú / Tạm trú / Tạm vắng: "
                        + rep.getPermanentResidenceCount() + " / " + rep.getTemporaryResidenceCount()
                        + " / " + rep.getTemporaryAbsenceCount()
                        + "   |   Biến động tháng: " + rep.getChangeSummary().getSummaryText()
        );

        return new ReportTable("Báo cáo tổng hợp nhân khẩu tháng " + rep.getPeriodDisplay(), info, cols, rows, footer);
    }
}
