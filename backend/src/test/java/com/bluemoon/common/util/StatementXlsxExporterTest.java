package com.bluemoon.common.util;

import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipInputStream;
import static org.assertj.core.api.Assertions.assertThat;

class StatementXlsxExporterTest {

    private static final List<String> HEADERS = List.of("Căn hộ", "Mã hộ", "Khoản thu", "Công thức",
            "Phải thu", "Đã thu", "Còn nợ", "Trạng thái", "Hạn nộp");

    @Test
    void fractionalAmountsAreNumericAndIdentifiersRemainText() throws Exception {
        byte[] bytes = StatementXlsxExporter.exportSheet("Bang ke", HEADERS, List.of(
                List.of("001", "HH01", "Phí dịch vụ", "=not a formula", "1000.50", "0", "1000.50", "UNPAID", "31/12/2026"),
                List.of("TỔNG CỘNG", "1 hộ", "", "", "1000.50", "0", "1000.50", "", "")));
        String sheet = part(bytes, "xl/worksheets/sheet1.xml");
        assertThat(sheet).contains("r=\"A2\" s=\"7\" t=\"inlineStr\"><is><t xml:space=\"preserve\">001",
                "r=\"E2\" s=\"3\" t=\"n\"><v>1000.5</v>",
                "r=\"F2\" s=\"2\" t=\"n\"><v>0</v>",
                "r=\"G3\" s=\"6\" t=\"n\"><v>1000.5</v>",
                "=not a formula", "state=\"frozen\"").doesNotContain("<f>");
        assertThat(part(bytes, "xl/styles.xml")).contains("numFmtId=\"4\"");
        assertThat(part(bytes, "xl/_rels/workbook.xml.rels")).contains("Target=\"styles.xml\"");
    }

    @Test
    void valuesBeyondExcelPrecisionAreRetainedAsExactText() throws Exception {
        byte[] bytes = StatementXlsxExporter.exportSheet("Bang ke", HEADERS, List.of(
                List.of("TỔNG CỘNG", "100 hộ", "", "", "1234567890123456.78", "", "", "", "")));
        assertThat(part(bytes, "xl/worksheets/sheet1.xml"))
                .contains("r=\"E2\" s=\"4\" t=\"inlineStr\"><is><t xml:space=\"preserve\">1234567890123456.78",
                        "r=\"F2\"/>", "r=\"G2\"/>");
    }

    private static String part(byte[] bytes, String name) throws Exception {
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (name.equals(entry.getName())) return new String(zip.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        throw new AssertionError("Missing XLSX part: " + name);
    }
}
