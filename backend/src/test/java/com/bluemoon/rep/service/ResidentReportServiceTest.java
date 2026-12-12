package com.bluemoon.rep.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.ResidentReportQueryProvider;
import com.bluemoon.common.integration.ResidentReportQueryProvider.MonthlyResidencySnapshot;
import com.bluemoon.common.integration.ResidentReportQueryProvider.ResidentChangeEventItem;
import com.bluemoon.common.integration.ResidentReportQueryProvider.ResidentSnapshotItem;
import com.bluemoon.rep.dto.ResidentMonthlyReportResponse;
import com.bluemoon.rep.service.ResidentReportService.ExportedReportFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – ResidentReportService (UC-REP-003, UC-REP-004)")
class ResidentReportServiceTest {

    @Mock
    private ResidentReportQueryProvider queryProvider;

    @Mock
    private AuditLogger auditLogger;

    private ResidentReportService service;

    @BeforeEach
    void setUp() {
        service = new ResidentReportService(queryProvider, auditLogger);
        ReflectionTestUtils.setField(service, "defaultChildMaxAge", 15);
        ReflectionTestUtils.setField(service, "defaultWorkingMinAge", 16);
        ReflectionTestUtils.setField(service, "defaultWorkingMaxAge", 60);
        ReflectionTestUtils.setField(service, "slaThresholdMs", 5000L);
    }

    @Test
    @DisplayName("Tổng hợp đúng số hộ, giới tính, nhóm tuổi (LC1), loại cư trú và biến động tháng theo định dạng MM/YYYY")
    void generateReport_aggregatesDemographicsAndMonthlyChanges() {
        YearMonth ym = YearMonth.of(2026, 11);
        LocalDate ref = LocalDate.of(2026, 11, 30);

        List<ResidentSnapshotItem> residents = List.of(
                new ResidentSnapshotItem(1L, "Nguyễn Văn Chủ Hộ", LocalDate.of(1990, 4, 10), "MALE",
                        "001090005678", "****5678", "0912345678", "Hà Nội", "Kỹ sư",
                        10L, "A1001", 10, 100L, "HH-A1001", "Chủ hộ", true,
                        "PERMANENT_RESIDENCE", LocalDate.of(2025, 1, 1)),
                new ResidentSnapshotItem(2L, "Nguyễn Minh Bé", LocalDate.of(2016, 6, 1), "FEMALE",
                        null, null, null, "Hà Nội", null,
                        10L, "A1001", 10, 100L, "HH-A1001", "Con", false,
                        "PERMANENT_RESIDENCE", LocalDate.of(2025, 1, 1)),
                new ResidentSnapshotItem(3L, "Trần Thị Bà", LocalDate.of(1958, 2, 15), "FEMALE",
                        "001158009999", "****9999", "0987654321", "Nam Định", "Hưu trí",
                        10L, "A1001", 10, 100L, "HH-A1001", "Mẹ", false,
                        "TEMPORARY_RESIDENCE", LocalDate.of(2026, 11, 2))
        );

        List<ResidentChangeEventItem> changes = List.of(
                new ResidentChangeEventItem(501L, LocalDate.of(2026, 11, 2), "RESIDENT_ADDED",
                        3L, "Trần Thị Bà", "****9999", "001158009999",
                        100L, "HH-A1001", "A1001", null, "{\"residenceType\":\"TEMPORARY_RESIDENCE\"}", "rm_user"),
                new ResidentChangeEventItem(502L, LocalDate.of(2026, 11, 18), "RESIDENT_MOVED_OUT",
                        4L, "Lê Văn Cũ", "****1111", "001095001111",
                        100L, "HH-A1001", "A1001", "{\"lifecycleStatus\":\"ACTIVE\"}", "{\"lifecycleStatus\":\"MOVED_OUT\"}", "rm_user")
        );

        when(queryProvider.queryMonthlySnapshot(ym)).thenReturn(new MonthlyResidencySnapshot(
                true, ym.atDay(1), ref, ref,
                10, 6, 4,
                6, 1, 0,
                residents, changes, null
        ));

        ResidentMonthlyReportResponse res = service.generateReport(
                "11/2026", null, null, "FULL_SUMMARY", null, null, null);

        assertThat(res.getPeriod()).isEqualTo("2026-11");
        assertThat(res.getPeriodDisplay()).isEqualTo("11/2026");
        assertThat(res.isEmpty()).isFalse();
        assertThat(res.getTotalActiveHouseholds()).isEqualTo(6);
        assertThat(res.getTotalResidents()).isEqualTo(3);
        assertThat(res.getMaleCount()).isEqualTo(1);
        assertThat(res.getFemaleCount()).isEqualTo(2);
        assertThat(res.getChildrenCount()).isEqualTo(1);
        assertThat(res.getWorkingAgeCount()).isEqualTo(1);
        assertThat(res.getSeniorCount()).isEqualTo(1);
        assertThat(res.getPermanentResidenceCount()).isEqualTo(2);
        assertThat(res.getTemporaryResidenceCount()).isEqualTo(1);
        assertThat(res.getChangeSummary().getMovedInCount()).isEqualTo(1);
        assertThat(res.getChangeSummary().getMovedOutCount()).isEqualTo(1);
        assertThat(res.getChangeSummary().getSummaryText()).contains("1 chuyển đến", "1 chuyển đi");
        assertThat(res.getResidents()).hasSize(3);
        assertThat(res.getMonthlyChanges()).hasSize(2);
    }

    @Test
    @DisplayName("LC1: Hỗ trợ tùy chỉnh ngưỡng tuổi trẻ em / lao động và từ chối ngưỡng không hợp lệ")
    void generateReport_customAgeThresholdsAndValidation() {
        YearMonth ym = YearMonth.of(2026, 10);
        LocalDate ref = ym.atEndOfMonth();

        // Nhân khẩu 17 tuổi: mặc định (<=15) là Lao động, nhưng khi cấu hình childMaxAge=17, workingMinAge=18 -> Trẻ em
        ResidentSnapshotItem teen = new ResidentSnapshotItem(
                10L, "Phạm Gia Huy", LocalDate.of(2009, 5, 10), "MALE",
                "001209001234", "****1234", null, null, "Học sinh",
                1L, "A0501", 5, 11L, "HH-A0501", "Con", false,
                "PERMANENT_RESIDENCE", LocalDate.of(2025, 3, 1));

        when(queryProvider.queryMonthlySnapshot(ym)).thenReturn(new MonthlyResidencySnapshot(
                true, ym.atDay(1), ref, ref, 1, 1, 0, 1, 0, 0, List.of(teen), List.of(), null));

        ResidentMonthlyReportResponse custom = service.generateReport(
                "2026-10", null, null, "DEMOGRAPHICS_ONLY", 17, 18, 55);
        assertThat(custom.getChildrenCount()).isEqualTo(1);
        assertThat(custom.getWorkingAgeCount()).isZero();
        assertThat(custom.getMonthlyChanges()).isEmpty();

        assertThatThrownBy(() -> service.generateReport("2026-10", null, null, "FULL_SUMMARY", 18, 18, 60))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("Ngưỡng độ tuổi không hợp lệ");
    }

    @Test
    @DisplayName("Bước 2.1 & 3.1: Từ chối kỳ báo cáo sai định dạng hoặc vượt tương lai; kỳ trống trả thông báo rõ")
    void generateReport_validatesPeriodAndHandlesEmptyData() {
        assertThatThrownBy(() -> service.generateReport("13/2026", null, null, null, null, null, null))
                .isInstanceOf(BlueMoonException.class);

        YearMonth future = YearMonth.now().plusMonths(2);
        assertThatThrownBy(() -> service.generateReport(future.toString(), null, null, null, null, null, null))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("không được vượt quá tháng hiện tại");

        YearMonth pastEmpty = YearMonth.of(2024, 1);
        when(queryProvider.queryMonthlySnapshot(pastEmpty)).thenReturn(new MonthlyResidencySnapshot(
                true, pastEmpty.atDay(1), pastEmpty.atEndOfMonth(), pastEmpty.atEndOfMonth(),
                5, 0, 5, 0, 0, 0, List.of(), List.of(), null));

        ResidentMonthlyReportResponse emptyRes = service.generateReport(
                "01/2024", null, null, null, null, null, null);
        assertThat(emptyRes.isEmpty()).isTrue();
        assertThat(emptyRes.getNotice()).contains("Không có dữ liệu");
    }

    @Test
    @DisplayName("UC-REP-004: Xuất Excel che CCCD với Mẫu chung, hiện đủ với Mẫu cơ quan chức năng, fallback mẫu lạ & xuất PDF kèm Audit")
    void exportReport_masksGeneralTemplateSupportsAuthorityFallbackAndPdfWithAudit() throws Exception {
        YearMonth ym = YearMonth.of(2026, 11);
        LocalDate ref = ym.atEndOfMonth();

        ResidentSnapshotItem res = new ResidentSnapshotItem(
                1L, "Đỗ Thanh Tùng", LocalDate.of(1992, 8, 20), "MALE",
                "001092008899", "****8899", "0909123456", "Hải Phòng", "Kiến trúc sư",
                1L, "B0802", 8, 2L, "HH-B0802", "Chủ hộ", true,
                "PERMANENT_RESIDENCE", LocalDate.of(2025, 6, 1));

        when(queryProvider.queryMonthlySnapshot(ym)).thenReturn(new MonthlyResidencySnapshot(
                true, ym.atDay(1), ref, ref, 2, 1, 1, 1, 0, 0, List.of(res), List.of(), null));

        // 1. Mẫu không tồn tại -> fallback về GENERAL (che CCCD ****8899, không lộ 001092008899)
        ExportedReportFile generalXlsx = service.exportReport(
                "11/2026", null, null, "FULL_SUMMARY", null, null, null,
                "UNKNOWN_TEMPLATE", "XLSX",
                9L, "quanly_hom", "RESIDENT_MANAGER", "127.0.0.1");

        assertThat(generalXlsx.templateFallback()).isTrue();
        assertThat(generalXlsx.appliedTemplate()).isEqualTo("GENERAL");
        String generalXml = extractSheetXml(generalXlsx.content());
        assertThat(generalXml).contains("****8899");
        assertThat(generalXml).doesNotContain("001092008899");

        // 2. Mẫu AUTHORITY -> hiển thị đầy đủ CCCD và quê quán
        ExportedReportFile authXlsx = service.exportReport(
                "11/2026", null, null, "FULL_SUMMARY", null, null, null,
                "AUTHORITY", "XLSX",
                9L, "quanly_hom", "RESIDENT_MANAGER", "127.0.0.1");

        assertThat(authXlsx.templateFallback()).isFalse();
        assertThat(authXlsx.appliedTemplate()).isEqualTo("AUTHORITY");
        String authXml = extractSheetXml(authXlsx.content());
        assertThat(authXml).contains("001092008899", "Hải Phòng");

        // 3. Xuất PDF bằng SimplePdfWriter (nhúng font DejaVuSans tiếng Việt) -> kiểm tra %PDF-1.4, %%EOF và Audit Log
        ExportedReportFile pdf = service.exportReport(
                "11/2026", null, null, "FULL_SUMMARY", null, null, null,
                "GENERAL", "PDF",
                1L, "admin", "ADMIN", "10.0.0.5");

        String pdfHeader = new String(pdf.content(), 0, 5, StandardCharsets.US_ASCII);
        String pdfTail = new String(pdf.content(), pdf.content().length - 16, 16, StandardCharsets.US_ASCII);
        assertThat(pdf.content().length).isGreaterThan(5000);
        assertThat(pdfHeader).isEqualTo("%PDF-");
        assertThat(pdfTail).contains("%%EOF");

        ArgumentCaptor<AuditLogRequest> captor = ArgumentCaptor.forClass(AuditLogRequest.class);
        verify(auditLogger, org.mockito.Mockito.times(3)).log(captor.capture());
        AuditLogRequest lastAudit = captor.getValue();
        assertThat(lastAudit.getActionType()).isEqualTo(AuditActionType.REP_RESIDENT_REPORT_EXPORTED);
        assertThat(lastAudit.getTargetType()).isEqualTo(AuditTargetType.REPORT);
        assertThat(lastAudit.getTargetId()).isEqualTo("2026-11");
    }

    private static String extractSheetXml(byte[] xlsxBytes) throws Exception {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(xlsxBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("xl/worksheets/sheet1.xml".equals(entry.getName())) {
                    return new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        throw new IllegalStateException("Không tìm thấy sheet1.xml trong tệp .xlsx");
    }
}
