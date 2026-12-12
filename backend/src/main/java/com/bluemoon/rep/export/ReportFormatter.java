package com.bluemoon.rep.export;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Định dạng hiển thị chung: tiền ngăn nghìn bằng dấu chấm (598.500), số nguyên, văn bản. */
public final class ReportFormatter {

    private static final DecimalFormatSymbols VN = symbols();

    private ReportFormatter() { }

    public static String format(ReportColumn.Type type, Object value) {
        if (value == null) return "";
        return switch (type) {
            case MONEY -> money(value instanceof BigDecimal b ? b : new BigDecimal(value.toString()));
            case INTEGER -> new DecimalFormat("#,##0", VN).format(((Number) value).longValue());
            case TEXT -> value.toString();
        };
    }

    public static String money(BigDecimal v) {
        if (v == null) return "0";
        boolean whole = v.stripTrailingZeros().scale() <= 0;
        return new DecimalFormat(whole ? "#,##0" : "#,##0.00", VN).format(v);
    }

    private static DecimalFormatSymbols symbols() {
        DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.ROOT);
        s.setGroupingSeparator('.');
        s.setDecimalSeparator(',');
        return s;
    }
}
