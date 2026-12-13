package com.bluemoon.common.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** FIN statement-only XLSX exporter. Other modules retain SimpleXlsxExporter. */
public final class StatementXlsxExporter {
    private StatementXlsxExporter() {}

    // E:G = household amounts, N:O = vehicle snapshot amounts. Identifiers remain text.
    private static final Set<Integer> MONEY = Set.of(4, 5, 6, 13, 14);
    private static final int[] WIDTHS = {16, 22, 30, 55, 22, 22, 22, 16, 15, 15, 20, 20, 16, 22, 33};

    public static byte[] exportSheet(String sheetName, List<String> headers, List<List<String>> rows) {
        if (headers.size() != 9 && headers.size() != 15) {
            throw new IllegalArgumentException("Unexpected FIN statement columns");
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            add(zip, "[Content_Types].xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                      <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                      <Default Extension="xml" ContentType="application/xml"/>
                      <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                      <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                      <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                    </Types>
                    """);
            add(zip, "_rels/.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                    </Relationships>
                    """);
            add(zip, "xl/workbook.xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets><sheet name="%s" sheetId="1" r:id="rId1"/></sheets>
                    </workbook>
                    """.formatted(xml(sheetName)));
            add(zip, "xl/_rels/workbook.xml.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                      <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
                    </Relationships>
                    """);
            // Built-in number formats 3 and 4: grouping, with zero or two decimal places.
            add(zip, "xl/styles.xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <fonts count="3">
                        <font><sz val="11"/><name val="Calibri"/></font>
                        <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
                        <font><b/><sz val="11"/><name val="Calibri"/></font>
                      </fonts>
                      <fills count="4">
                        <fill><patternFill patternType="none"/></fill>
                        <fill><patternFill patternType="gray125"/></fill>
                        <fill><patternFill patternType="solid"><fgColor rgb="FF24496C"/><bgColor indexed="64"/></patternFill></fill>
                        <fill><patternFill patternType="solid"><fgColor rgb="FFE6EEF5"/><bgColor indexed="64"/></patternFill></fill>
                      </fills>
                      <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
                      <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                      <cellXfs count="8">
                        <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"><alignment vertical="top" wrapText="1"/></xf>
                        <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
                        <xf numFmtId="3" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
                        <xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
                        <xf numFmtId="0" fontId="2" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment wrapText="1" vertical="top"/></xf>
                        <xf numFmtId="3" fontId="2" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1" applyNumberFormat="1"/>
                        <xf numFmtId="4" fontId="2" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1" applyNumberFormat="1"/>
                        <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>
                      </cellXfs>
                      <cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
                    </styleSheet>
                    """);

            StringBuilder sheet = new StringBuilder("""
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                    <sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/><selection pane="bottomLeft" activeCell="A2" sqref="A2"/></sheetView></sheetViews>
                    <sheetFormatPr defaultRowHeight="18"/>
                    <cols>
                    """);
            for (int i = 0; i < headers.size(); i++) {
                sheet.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1)
                        .append("\" width=\"").append(WIDTHS[i]).append("\" customWidth=\"1\"/>\n");
            }
            sheet.append("</cols><sheetData>\n");
            appendRow(sheet, 1, headers, true);
            int index = 2;
            for (List<String> row : rows) {
                if (row.size() != headers.size()) throw new IllegalArgumentException("Inconsistent statement row");
                appendRow(sheet, index++, row, false);
            }
            sheet.append("</sheetData></worksheet>");
            add(zip, "xl/worksheets/sheet1.xml", sheet.toString());
            zip.finish();
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Không tạo được tệp Excel bảng kê", ex);
        }
    }

    private static void appendRow(StringBuilder out, int index, List<String> cells, boolean header) {
        boolean total = !header && "TỔNG CỘNG".equals(cells.getFirst());
        // Reserve sufficient vertical space for the longest wrapped text cell.
        int lines = 1;
        for (int i = 0; i < cells.size(); i++) {
            String s = cells.get(i);
            if (s == null || (!header && MONEY.contains(i))) continue;
            int capacity = Math.max(1, (int)(WIDTHS[i] * .85));
            int count = 0;
            for (String line : s.split("\\R", -1)) count += Math.max(1, (line.length() + capacity - 1) / capacity);
            lines = Math.max(lines, count);
        }
        int height = Math.min(409, Math.max(header ? 36 : 24, lines * 18 + 6));
        out.append("<row r=\"").append(index).append("\" ht=\"").append(height).append("\" customHeight=\"1\">\n");
        for (int i = 0; i < cells.size(); i++) {
            String value = cells.get(i) == null ? "" : cells.get(i);
            String ref = String.valueOf((char)('A' + i)) + index;
            if (!header && MONEY.contains(i) && value.isEmpty()) {
                out.append("<c r=\"").append(ref).append("\"/>\n");
            } else if (!header && MONEY.contains(i) && new BigDecimal(value).stripTrailingZeros().precision() <= 15) {
                BigDecimal amount = new BigDecimal(value).stripTrailingZeros();
                int style = amount.scale() <= 0 ? (total ? 5 : 2) : (total ? 6 : 3);
                out.append("<c r=\"").append(ref).append("\" s=\"").append(style)
                        .append("\" t=\"n\"><v>").append(amount.toPlainString()).append("</v></c>\n");
            } else {
                // Text remains text; amounts beyond Excel precision retain their exact text.
                int style = header ? 1 : total ? 4 : 7;
                out.append("<c r=\"").append(ref).append("\" s=\"").append(style)
                        .append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                        .append(xml(value)).append("</t></is></c>\n");
            }
        }
        out.append("</row>\n");
    }

    private static void add(ZipOutputStream zip, String name, String text) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(text.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String xml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
