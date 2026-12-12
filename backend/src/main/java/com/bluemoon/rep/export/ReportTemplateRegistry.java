package com.bluemoon.rep.export;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Danh mục biểu mẫu: mẫu dựng sẵn + mẫu cấu hình trong application.yml. */
@Component
public class ReportTemplateRegistry {

    /** Kết quả chọn biểu mẫu; notice != null khi phải dùng mẫu chung thay thế (UC-REP-004 3.1). */
    public record Resolved(ReportTemplate template, String notice) { }

    private final Map<String, ReportTemplate> templates = new LinkedHashMap<>();

    @Autowired
    public ReportTemplateRegistry(ReportTemplateProperties properties) {
        templates.put(ReportTemplate.GENERAL_CODE, ReportTemplate.general());
        templates.put("FEE_DEBT", new ReportTemplate("FEE_DEBT", "Danh sách hộ còn nợ", "FEE_STATISTICS",
                "Danh sách hộ còn nợ", List.of("unitCode", "householdCode", "remainingDebt", "status"), false));
        templates.put("RESIDENT_AUTHORITY", new ReportTemplate("RESIDENT_AUTHORITY",
                "Biểu mẫu cơ quan chức năng (đầy đủ CCCD)", ResidentMonthlyReportProvider.TYPE,
                "Danh sách nhân khẩu phục vụ cơ quan chức năng",
                List.of("unitCode", "householdCode", "fullName", "dateOfBirth", "genderLabel",
                        "nationalId", "relationshipToHead", "residenceTypeLabel"), true));
        templates.put("RESIDENT_CHANGES_AUTHORITY", new ReportTemplate("RESIDENT_CHANGES_AUTHORITY",
                "Biểu mẫu biến động cư trú cơ quan chức năng", ResidentChangesReportProvider.TYPE,
                "Danh sách biến động nhân khẩu trong tháng",
                List.of("occurredOn", "eventTypeLabel", "residentName", "nationalId",
                        "unitCode", "householdCode", "recordedBy"), true));
        if (properties != null && properties.getTemplates() != null) {
            properties.getTemplates().forEach((code, c) -> templates.put(code, new ReportTemplate(
                    code, c.getName() != null ? c.getName() : code,
                    c.getReportType() != null ? c.getReportType() : "*",
                    c.getTitle(), c.getColumns(), c.isIncludeSensitive())));
        }
    }

    ReportTemplateRegistry(Map<String, ReportTemplate> fixed) {   // dùng cho test
        templates.putAll(fixed);
        templates.putIfAbsent(ReportTemplate.GENERAL_CODE, ReportTemplate.general());
    }

    public Resolved resolve(String code, String reportType) {
        if (code == null || code.isBlank() || ReportTemplate.GENERAL_CODE.equalsIgnoreCase(code)) {
            return new Resolved(ReportTemplate.general(), null);
        }
        ReportTemplate t = templates.get(code);
        if (t == null || !t.appliesTo(reportType)) {
            return new Resolved(ReportTemplate.general(),
                    "Biểu mẫu '" + code + "' chưa được cấu hình cho báo cáo này, đã dùng mẫu chung");
        }
        return new Resolved(t, null);
    }

    public List<ReportTemplate> forType(String reportType) {
        List<ReportTemplate> out = new ArrayList<>();
        for (ReportTemplate t : templates.values()) if (t.appliesTo(reportType)) out.add(t);
        return out;
    }
}
