package com.bluemoon.rep.export;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Unit Tests – UC-REP-004 biểu mẫu & dựng file")
class ReportExportCoreTest {

    private ReportTable sample(int rows) {
        List<ReportColumn> cols = List.of(
                ReportColumn.text("unitCode", "Căn hộ", 1),
                ReportColumn.text("householdCode", "Mã hộ", 1.4),
                ReportColumn.money("remainingDebt", "Còn nợ", 1.2),
                ReportColumn.text("nationalId", "CCCD", 1.3).asSensitive());
        List<Map<String, Object>> data = new ArrayList<>();
        for (int i = 0; i < rows; i++) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("unitCode", "A" + (1000 + i));
            r.put("householdCode", "HH-A" + (1000 + i));
            r.put("remainingDebt", new BigDecimal("198500.00"));
            r.put("nationalId", "001088001234");
            data.add(r);
        }
        return new ReportTable("Thống kê", List.of("Kỳ thu: 2026-11"), cols, data, List.of("Tổng: 1"));
    }

    @Test
    @DisplayName("Mẫu chung: bỏ cột nhạy cảm (LC1 – che dữ liệu cá nhân)")
    void generalTemplateDropsSensitiveColumns() {
        ReportTable t = sample(2).project(ReportTemplate.general());
        assertThat(t.columns()).extracting(ReportColumn::key).containsExactly("unitCode", "householdCode", "remainingDebt");
        assertThat(t.rows().get(0)).doesNotContainKey("nationalId");
    }

    @Test
    @DisplayName("Biểu mẫu cấu hình: chọn & sắp xếp cột, đổi tiêu đề; cột nhạy cảm chỉ khi biểu mẫu cho phép")
    void configuredTemplate() {
        ReportTemplate official = new ReportTemplate("OFFICIAL", "CQ", "*", "DANH SÁCH",
                List.of("nationalId", "unitCode"), true);
        ReportTable t = sample(1).project(official);
        assertThat(t.columns()).extracting(ReportColumn::key).containsExactly("nationalId", "unitCode");
        assertThat(t.title()).isEqualTo("DANH SÁCH");

        ReportTemplate noSensitive = new ReportTemplate("X", "x", "*", null, List.of("nationalId", "unitCode"), false);
        assertThat(sample(1).project(noSensitive).columns()).extracting(ReportColumn::key).containsExactly("unitCode");
    }

    @Test
    @DisplayName("Biểu mẫu chưa cấu hình → dùng mẫu chung kèm thông báo (UC-REP-004 3.1)")
    void unknownTemplateFallsBackToGeneral() {
        ReportTemplateRegistry reg = new ReportTemplateRegistry(Map.of());
        ReportTemplateRegistry.Resolved r = reg.resolve("KHONG_CO", "FEE_STATISTICS");
        assertThat(r.template().code()).isEqualTo("GENERAL");
        assertThat(r.notice()).contains("KHONG_CO");
        assertThat(reg.resolve(null, "FEE_STATISTICS").notice()).isNull();
    }

    @Test
    @DisplayName("Biểu mẫu của loại báo cáo khác không áp dụng được")
    void templateForOtherReportTypeNotApplied() {
        ReportTemplateRegistry reg = new ReportTemplateRegistry(Map.of(
                "POP", new ReportTemplate("POP", "Nhân khẩu", "POPULATION_SUMMARY", null, List.of(), false)));
        assertThat(reg.resolve("POP", "FEE_STATISTICS").template().code()).isEqualTo("GENERAL");
        assertThat(reg.resolve("POP", "POPULATION_SUMMARY").template().code()).isEqualTo("POP");
    }

    @Test
    @DisplayName("PDF: hợp lệ, nhiều trang khi dữ liệu dài; Excel: tệp zip .xlsx")
    void rendersPdfAndExcel() {
        ReportTable t = sample(150).project(ReportTemplate.general());
        byte[] pdf = ReportFileRenderer.pdf(t, "ketoan01", LocalDateTime.of(2026, 12, 12, 10, 0));
        String head = new String(pdf, 0, 8, StandardCharsets.ISO_8859_1);
        assertThat(head).startsWith("%PDF-1.5");
        assertThat(new String(pdf, StandardCharsets.ISO_8859_1).split("/Type /Page ", -1).length - 1).isGreaterThan(1);

        byte[] xlsx = ReportFileRenderer.excel(t);
        assertThat(xlsx[0]).isEqualTo((byte) 'P');
        assertThat(xlsx[1]).isEqualTo((byte) 'K');
    }

    @Test
    @DisplayName("Báo cáo không có dòng nào vẫn xuất được file")
    void emptyReportStillRenders() {
        ReportTable t = sample(0).project(ReportTemplate.general());
        assertThat(ReportFileRenderer.pdf(t, "x", LocalDateTime.now()).length).isGreaterThan(1000);
        assertThat(ReportFileRenderer.excel(t).length).isGreaterThan(100);
    }

    @Test
    @DisplayName("Định dạng tiền: ngăn nghìn bằng dấu chấm")
    void formatsMoney() {
        assertThat(ReportFormatter.money(new BigDecimal("598500.00"))).isEqualTo("598.500");
        assertThat(ReportFormatter.money(new BigDecimal("1000.5"))).isEqualTo("1.000,50");
    }
}
