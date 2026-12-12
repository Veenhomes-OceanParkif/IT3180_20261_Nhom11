package com.bluemoon.rep.export;

/** Cột của một bảng báo cáo. sensitive = dữ liệu cá nhân nhạy cảm, chỉ xuất khi biểu mẫu cho phép (UC-REP-004 LC1). */
public record ReportColumn(String key, String label, Type type, double weight, boolean sensitive) {

    public enum Type { TEXT, MONEY, INTEGER }

    public static ReportColumn text(String key, String label, double weight) {
        return new ReportColumn(key, label, Type.TEXT, weight, false);
    }

    public static ReportColumn money(String key, String label, double weight) {
        return new ReportColumn(key, label, Type.MONEY, weight, false);
    }

    public static ReportColumn integer(String key, String label, double weight) {
        return new ReportColumn(key, label, Type.INTEGER, weight, false);
    }

    public ReportColumn asSensitive() {
        return new ReportColumn(key, label, type, weight, true);
    }
}
