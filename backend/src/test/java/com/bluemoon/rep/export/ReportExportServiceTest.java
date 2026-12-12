package com.bluemoon.rep.export;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.rep.export.ReportExportService.ExportResult;
import com.bluemoon.rep.export.ReportExportService.Format;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – ReportExportService (UC-REP-004)")
class ReportExportServiceTest {

    @Mock AuditLogger auditLogger;
    ReportExportService service;

    /** Provider giả: chỉ ACCOUNTANT được xuất. */
    static class FakeProvider implements ReportProvider {
        public String type() { return "FAKE"; }
        public String displayName() { return "Báo cáo giả"; }
        public Set<String> allowedRoles() { return Set.of("ACCOUNTANT"); }
        public List<String> paramKeys() { return List.of("status"); }
        public ReportTable build(Map<String, String> params, String role) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("a", "x");
            row.put("b", new BigDecimal("1500"));
            return new ReportTable("Báo cáo giả", List.of(),
                    List.of(ReportColumn.text("a", "Cột A", 1), ReportColumn.money("b", "Cột B", 1)),
                    List.of(row), List.of());
        }
    }

    @BeforeEach
    void setUp() {
        service = new ReportExportService(List.of(new FakeProvider()), new ReportTemplateRegistry(Map.of()), auditLogger);
    }

    @Test
    @DisplayName("Chính: xuất PDF thành công, đặt tên file và ghi Audit REP_REPORT_EXPORTED")
    void exportPdf_ok_writesAudit() {
        ExportResult r = service.export("fake", null, Format.PDF, Map.of("status", "PAID"), 3L, "ketoan01", "ACCOUNTANT", "127.0.0.1");

        assertThat(r.contentType()).isEqualTo("application/pdf");
        assertThat(r.filename()).startsWith("fake-general-").endsWith(".pdf");
        assertThat(r.notice()).isNull();
        ArgumentCaptor<AuditLogRequest> cap = ArgumentCaptor.forClass(AuditLogRequest.class);
        verify(auditLogger).log(cap.capture());
        assertThat(cap.getValue().getActionType()).isEqualTo(AuditActionType.REP_REPORT_EXPORTED);
        assertThat(cap.getValue().getDetails()).contains("FAKE").contains("GENERAL").contains("status=PAID");
    }

    @Test
    @DisplayName("Xuất Excel .xlsx")
    void exportExcel_ok() {
        ExportResult r = service.export("FAKE", "GENERAL", Format.EXCEL, Map.of(), 3L, "ketoan01", "ACCOUNTANT", "ip");
        assertThat(r.filename()).endsWith(".xlsx");
        assertThat(r.content()[0]).isEqualTo((byte) 'P');
    }

    @Test
    @DisplayName("2.1: Vai trò không đủ quyền → 403 và không ghi Audit xuất")
    void exportForbiddenRole() {
        assertThatThrownBy(() -> service.export("FAKE", null, Format.PDF, Map.of(), 9L, "canbo01", "RESIDENT_MANAGER", "ip"))
                .isInstanceOf(BlueMoonException.class);
        verify(auditLogger, never()).log(any());
    }

    @Test
    @DisplayName("3.1: Biểu mẫu chưa cấu hình → dùng mẫu chung và trả thông báo")
    void unknownTemplateReturnsNotice() {
        ExportResult r = service.export("FAKE", "NOPE", Format.PDF, Map.of(), 3L, "ketoan01", "ACCOUNTANT", "ip");
        assertThat(r.notice()).contains("NOPE");
        assertThat(r.filename()).contains("-general-");
    }

    @Test
    @DisplayName("Loại báo cáo không tồn tại / thiếu định dạng → 400")
    void badInputs() {
        assertThatThrownBy(() -> service.export("KHONG_CO", null, Format.PDF, Map.of(), 1L, "u", "ACCOUNTANT", "ip"))
                .isInstanceOf(BlueMoonException.class);
        assertThatThrownBy(() -> service.export("FAKE", null, null, Map.of(), 1L, "u", "ACCOUNTANT", "ip"))
                .isInstanceOf(BlueMoonException.class);
        assertThatThrownBy(() -> service.export(" ", null, Format.PDF, Map.of(), 1L, "u", "ACCOUNTANT", "ip"))
                .isInstanceOf(BlueMoonException.class);
    }

    @Test
    @DisplayName("Catalog chỉ liệt kê báo cáo mà vai trò được xuất")
    void catalogFilteredByRole() {
        assertThat(service.catalog("ACCOUNTANT")).extracting(ReportExportService.CatalogEntry::type).containsExactly("FAKE");
        assertThat(service.catalog("RESIDENT_MANAGER")).isEmpty();
    }
}
