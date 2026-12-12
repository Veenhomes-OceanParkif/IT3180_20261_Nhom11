package com.bluemoon.rep.export;

import java.util.List;

/**
 * Biểu mẫu xuất báo cáo (UC-REP-004).
 *
 * @param code             mã biểu mẫu, ví dụ GENERAL
 * @param name             tên hiển thị
 * @param reportType       loại báo cáo áp dụng, "*" = mọi loại
 * @param title            tiêu đề in trên file (null = dùng tiêu đề của báo cáo)
 * @param columnKeys       danh sách và thứ tự cột; null/rỗng = toàn bộ cột
 * @param includeSensitive true = cho phép xuất cột dữ liệu cá nhân nhạy cảm
 */
public record ReportTemplate(String code, String name, String reportType, String title,
                             List<String> columnKeys, boolean includeSensitive) {

    public static final String GENERAL_CODE = "GENERAL";

    /** Mẫu chung: mọi loại báo cáo, toàn bộ cột không nhạy cảm. */
    public static ReportTemplate general() {
        return new ReportTemplate(GENERAL_CODE, "Mẫu chung", "*", null, List.of(), false);
    }

    public boolean appliesTo(String type) {
        return "*".equals(reportType) || reportType.equalsIgnoreCase(type);
    }
}
