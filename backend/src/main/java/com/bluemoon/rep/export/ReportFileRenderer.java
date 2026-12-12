package com.bluemoon.rep.export;

import com.bluemoon.common.util.SimplePdfWriter;
import com.bluemoon.common.util.SimpleXlsxExporter;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Dựng file PDF / Excel từ {@link ReportTable} (đã áp biểu mẫu). Không phụ thuộc Spring. */
public final class ReportFileRenderer {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String ORG = "BAN QUẢN TRỊ CHUNG CƯ BLUEMOON";

    private ReportFileRenderer() { }

    public static byte[] pdf(ReportTable table, String generatedBy, LocalDateTime now) {
        SimplePdfWriter pdf = new SimplePdfWriter();
        pdf.paragraph(ORG, 12, true, 1);
        pdf.paragraph(table.title().toUpperCase(), 14, true, 1);
        pdf.hr();
        for (String line : table.infoLines()) pdf.paragraph(line, 10, false, 0);
        pdf.paragraph("Người xuất: " + generatedBy + "  –  " + now.format(STAMP), 9, false, 0);
        pdf.space(6);

        float[] widths = widths(table.columns());
        boolean[] right = new boolean[widths.length];
        String[] heads = new String[widths.length];
        for (int i = 0; i < widths.length; i++) {
            ReportColumn c = table.columns().get(i);
            heads[i] = c.label();
            right[i] = c.type() != ReportColumn.Type.TEXT;
        }
        pdf.row(widths, heads, right, true, true, 9f);

        if (table.rows().isEmpty()) {
            pdf.space(6);
            pdf.paragraph("Không có dữ liệu trong phạm vi đã chọn.", 10, false, 0);
        }
        for (Map<String, Object> row : table.rows()) {
            if (pdf.remaining() < 40) {          // sang trang mới thì lặp lại dòng tiêu đề
                pdf.newPage();
                pdf.row(widths, heads, right, true, true, 9f);
            }
            String[] cells = new String[widths.length];
            for (int i = 0; i < widths.length; i++) {
                ReportColumn c = table.columns().get(i);
                cells[i] = ReportFormatter.format(c.type(), row.get(c.key()));
            }
            pdf.row(widths, cells, right, false, false, 9f);
        }
        if (!table.footerLines().isEmpty()) {
            pdf.space(8);
            for (String f : table.footerLines()) pdf.paragraph(f, 10, true, 0);
        }
        return pdf.toBytes();
    }

    public static byte[] excel(ReportTable table) {
        List<String> headers = new ArrayList<>();
        for (ReportColumn c : table.columns()) headers.add(c.label());
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> row : table.rows()) {
            List<String> cells = new ArrayList<>();
            for (ReportColumn c : table.columns()) cells.add(ReportFormatter.format(c.type(), row.get(c.key())));
            rows.add(cells);
        }
        for (String f : table.footerLines()) {
            List<String> cells = new ArrayList<>();
            for (int i = 0; i < headers.size(); i++) cells.add(i == 0 ? f : "");
            rows.add(cells);
        }
        return SimpleXlsxExporter.exportSheet(sheetName(table.title()), headers, rows);
    }

    /** Chia 515pt chiều ngang trang A4 theo trọng số cột. */
    static float[] widths(List<ReportColumn> cols) {
        double total = cols.stream().mapToDouble(ReportColumn::weight).sum();
        float usable = SimplePdfWriter.PAGE_W - 2 * SimplePdfWriter.MARGIN;
        float[] w = new float[cols.size()];
        for (int i = 0; i < w.length; i++) w[i] = (float) (cols.get(i).weight() / total * usable);
        return w;
    }

    static String sheetName(String title) {
        String s = title.replaceAll("[\\\\/?*\\[\\]:]", " ").trim();
        return s.length() > 31 ? s.substring(0, 31) : (s.isEmpty() ? "Bao cao" : s);
    }
}
