package com.bluemoon.rep.export;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Xuất dữ liệu báo cáo theo biểu mẫu Excel / PDF – UC-REP-004 (Sprint 3, WBS 3.5.3, FR-REP-004, BR-REP-002).
 * Điều phối: kiểm quyền → lấy dữ liệu từ ReportProvider → áp biểu mẫu → dựng file → ghi Audit Log.
 */
@Service
public class ReportExportService {

    public enum Format { PDF, EXCEL }

    public record ExportResult(byte[] content, String filename, String contentType, String notice) { }

    public record TemplateInfo(String code, String name) { }

    public record CatalogEntry(String type, String displayName, List<String> paramKeys, List<TemplateInfo> templates) { }

    private final Map<String, ReportProvider> providers = new LinkedHashMap<>();
    private final ReportTemplateRegistry templateRegistry;
    private final AuditLogger auditLogger;

    public ReportExportService(List<ReportProvider> providerList, ReportTemplateRegistry templateRegistry,
                               AuditLogger auditLogger) {
        for (ReportProvider p : providerList) providers.put(p.type(), p);
        this.templateRegistry = templateRegistry;
        this.auditLogger = auditLogger;
    }

    /** Các báo cáo mà vai trò hiện tại được phép xuất, kèm biểu mẫu áp dụng. */
    public List<CatalogEntry> catalog(String role) {
        List<CatalogEntry> out = new ArrayList<>();
        for (ReportProvider p : providers.values()) {
            if (!p.allowedRoles().contains(role)) continue;
            List<TemplateInfo> ts = templateRegistry.forType(p.type()).stream()
                    .map(t -> new TemplateInfo(t.code(), t.name())).toList();
            out.add(new CatalogEntry(p.type(), p.displayName(), p.paramKeys(), ts));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public ExportResult export(String reportType, String templateCode, Format format, Map<String, String> params,
                               Long actorId, String actorUsername, String actorRole, String clientIp) {
        if (reportType == null || reportType.isBlank()) {
            throw BlueMoonException.badRequest("Vui lòng chọn báo cáo cần xuất");
        }
        if (format == null) {
            throw BlueMoonException.badRequest("Vui lòng chọn định dạng xuất (PDF hoặc Excel)");
        }
        ReportProvider provider = providers.get(reportType.trim().toUpperCase());
        if (provider == null) {
            throw BlueMoonException.badRequest("Loại báo cáo không tồn tại: " + reportType);
        }
        if (!provider.allowedRoles().contains(actorRole)) {                       // UC-REP-004 2.1
            throw BlueMoonException.forbidden("Bạn không có quyền thực hiện thao tác này");
        }

        ReportTemplateRegistry.Resolved resolved = templateRegistry.resolve(templateCode, provider.type());  // 3.1
        Map<String, String> safeParams = params == null ? Map.of() : params;
        ReportTable table = provider.build(safeParams, actorRole).project(resolved.template());

        byte[] content;
        String ext;
        String contentType;
        try {
            if (format == Format.PDF) {
                content = ReportFileRenderer.pdf(table, actorUsername, LocalDateTime.now());
                ext = ".pdf";
                contentType = "application/pdf";
            } else {
                content = ReportFileRenderer.excel(table);
                ext = ".xlsx";
                contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            }
        } catch (RuntimeException e) {                                              // 3.2
            throw BlueMoonException.internalError("Không tạo được tệp báo cáo, vui lòng thử lại");
        }

        String filename = provider.type().toLowerCase().replace('_', '-') + "-" + resolved.template().code().toLowerCase()
                + "-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ext;

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId).actorUsername(actorUsername).actorRole(actorRole)
                .actionType(AuditActionType.REP_REPORT_EXPORTED)
                .targetType(AuditTargetType.REPORT)
                .targetId(provider.type())
                .details(String.format("Xuất báo cáo %s, biểu mẫu %s, định dạng %s, %d dòng, cột [%s], tham số %s",
                        provider.type(), resolved.template().code(), format, table.rows().size(),
                        String.join(",", table.columns().stream().map(ReportColumn::key).toList()),
                        new TreeMap<>(safeParams)))
                .clientIp(clientIp)
                .build());

        return new ExportResult(content, filename, contentType, resolved.notice());
    }
}
