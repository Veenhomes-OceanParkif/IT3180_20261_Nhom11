package com.bluemoon.common.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Unit Tests – SimplePdfWriter")
class SimplePdfWriterTest {

    @Test
    @DisplayName("Sinh PDF hợp lệ có tiếng Việt, tự sang trang khi bảng dài")
    void generatesValidMultiPagePdf() {
        SimplePdfWriter pdf = new SimplePdfWriter();
        pdf.paragraph("THÔNG BÁO THU PHÍ – Kỳ 2026-11", 12, true, 1);
        float[] w = {50, 465};
        for (int i = 0; i < 120; i++) {
            pdf.row(w, new String[]{String.valueOf(i), "Phí quản lý chung cư"}, null, false, false, 10);
        }
        byte[] bytes = pdf.toBytes();

        String text = new String(bytes, StandardCharsets.ISO_8859_1);
        assertThat(text).startsWith("%PDF-1.5").contains("%%EOF");
        assertThat(countOccurrences(text, "/Type /Page ")).isGreaterThan(1);
    }

    @Test
    @DisplayName("Đo độ rộng chữ > 0 và tự xuống dòng khi vượt độ rộng cột")
    void wrapsLongText() {
        SimplePdfWriter pdf = new SimplePdfWriter();
        assertThat(pdf.width("Căn hộ A1205", 10, false)).isGreaterThan(0);
        assertThat(pdf.wrap("Phí quản lý chung cư tháng 11/2026 của căn hộ", 80, 10, false).size()).isGreaterThan(1);
    }

    private static int countOccurrences(String s, String sub) {
        int n = 0, i = 0;
        while ((i = s.indexOf(sub, i)) >= 0) { n++; i += sub.length(); }
        return n;
    }
}
