package com.bluemoon.rep.export;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Biểu mẫu báo cáo cấu hình được trong application.yml (UC-REP-004), ví dụ:
 * <pre>
 * app:
 *   report:
 *     templates:
 *       RESIDENT_OFFICIAL:
 *         name: Mẫu danh sách cư trú gửi công an phường
 *         report-type: POPULATION_SUMMARY
 *         title: DANH SÁCH NHÂN KHẨU
 *         columns: [unitCode, fullName, dateOfBirth, nationalId]
 *         include-sensitive: true
 * </pre>
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.report")
public class ReportTemplateProperties {

    private Map<String, TemplateConfig> templates = new LinkedHashMap<>();

    @Data
    public static class TemplateConfig {
        private String name;
        private String reportType = "*";
        private String title;
        private List<String> columns = new ArrayList<>();
        private boolean includeSensitive;
    }
}
