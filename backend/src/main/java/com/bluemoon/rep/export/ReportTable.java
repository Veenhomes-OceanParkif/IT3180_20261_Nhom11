package com.bluemoon.rep.export;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Dữ liệu báo cáo ở dạng bảng, độc lập định dạng file. */
public record ReportTable(String title, List<String> infoLines, List<ReportColumn> columns,
                          List<Map<String, Object>> rows, List<String> footerLines) {

    /**
     * Áp biểu mẫu: chọn/sắp xếp cột, loại cột nhạy cảm nếu biểu mẫu không cho phép, đổi tiêu đề.
     * Chỉ giữ lại cột thuộc biểu mẫu nên dữ liệu cá nhân ngoài biểu mẫu không bao giờ rời hệ thống.
     */
    public ReportTable project(ReportTemplate template) {
        List<ReportColumn> allowed = new ArrayList<>();
        for (ReportColumn c : columns) {
            if (!c.sensitive() || template.includeSensitive()) allowed.add(c);
        }
        List<ReportColumn> chosen = new ArrayList<>();
        List<String> keys = template.columnKeys();
        if (keys == null || keys.isEmpty()) {
            chosen = allowed;
        } else {
            for (String k : keys) {
                allowed.stream().filter(c -> c.key().equals(k)).findFirst().ifPresent(chosen::add);
            }
            if (chosen.isEmpty()) chosen = allowed; // cấu hình sai khóa cột → quay về toàn bộ cột
        }
        List<Map<String, Object>> projected = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> r = new LinkedHashMap<>();
            for (ReportColumn c : chosen) r.put(c.key(), row.get(c.key()));
            projected.add(r);
        }
        String t = template.title() != null && !template.title().isBlank() ? template.title() : title;
        return new ReportTable(t, infoLines, chosen, projected, footerLines);
    }
}
