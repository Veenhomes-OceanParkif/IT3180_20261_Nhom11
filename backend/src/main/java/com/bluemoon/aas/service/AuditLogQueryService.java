package com.bluemoon.aas.service;

import com.bluemoon.aas.dto.AuditLogResponse;
import com.bluemoon.aas.repository.AuditLogQueryRepository;
import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.util.SimpleXlsxExporter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Nghiệp vụ tra cứu, lọc và xuất Excel Nhật ký thao tác – UC-AAS-004 (WBS 3.1.1).
 * Chỉ đọc dữ liệu audit_logs; riêng thao tác xuất Excel ghi thêm bản ghi AUDIT_LOG_EXPORTED (BR-REP-002).
 */
@Service
@RequiredArgsConstructor
public class AuditLogQueryService {

    private static final DateTimeFormatter DISPLAY_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final int MAX_EXPORT_ROWS = 10_000;

    private final AuditLogQueryRepository auditLogQueryRepository;
    private final AuditLogger auditLogger;

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> searchAuditLogs(LocalDate fromDate,
                                                  LocalDate toDate,
                                                  String actorUsername,
                                                  String actionType,
                                                  String targetType,
                                                  String keyword,
                                                  Pageable pageable) {
        validateDateRange(fromDate, toDate);

        LocalDateTime fromTime = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toTime = toDate != null ? toDate.atTime(LocalTime.MAX) : null;

        return auditLogQueryRepository.search(
                        fromTime,
                        toTime,
                        normalizeLowerLike(actorUsername),
                        normalizeUpperLike(actionType),
                        normalizeUpperExact(targetType),
                        normalizeLowerLike(keyword),
                        pageable)
                .map(AuditLogResponse::from);
    }

    @Transactional(readOnly = true)
    public AuditLogResponse getAuditLogDetail(Long id) {
        return auditLogQueryRepository.findById(id)
                .map(AuditLogResponse::from)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy bản ghi nhật ký thao tác với ID: " + id));
    }

    // Không đặt @Transactional bao ngoài: searchAuditLogs() tự mở/đóng transaction chỉ đọc ngắn,
    // tránh giữ JDBC connection trong lúc dựng file XLSX và tránh pool deadlock khi auditLogger.log() mở REQUIRES_NEW.
    public byte[] exportAuditLogsExcel(LocalDate fromDate,
                                       LocalDate toDate,
                                       String actorUsername,
                                       String actionType,
                                       String targetType,
                                       String keyword,
                                       Long actorId,
                                       String currentUsername,
                                       String currentRole,
                                       String clientIp) {
        validateDateRange(fromDate, toDate);

        Pageable exportPage = PageRequest.of(
                0,
                MAX_EXPORT_ROWS,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        List<AuditLogResponse> items = searchAuditLogs(
                fromDate, toDate, actorUsername, actionType, targetType, keyword, exportPage)
                .getContent();

        List<String> headers = List.of(
                "STT", "Thời điểm", "Tài khoản", "Vai trò", "Thao tác",
                "Đối tượng", "Mã đối tượng", "Chi tiết", "Địa chỉ IP"
        );
        List<List<String>> rows = new ArrayList<>(items.size());
        int stt = 1;
        for (AuditLogResponse item : items) {
            rows.add(List.of(
                    String.valueOf(stt++),
                    item.getCreatedAt() != null ? item.getCreatedAt().format(DISPLAY_FMT) : "",
                    nullToEmpty(item.getActorUsername()),
                    nullToEmpty(item.getActorRole()),
                    nullToEmpty(item.getActionType()),
                    nullToEmpty(item.getTargetType()),
                    nullToEmpty(item.getTargetId()),
                    nullToEmpty(item.getDetails()),
                    nullToEmpty(item.getClientIp())
            ));
        }

        byte[] xlsx = SimpleXlsxExporter.exportSheet("Nhat ky thao tac", headers, rows);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(currentUsername)
                .actorRole(currentRole)
                .actionType(AuditActionType.AUDIT_LOG_EXPORTED)
                .targetType(AuditTargetType.AUDIT_LOG)
                .details("Xuất " + items.size() + " bản ghi nhật ký thao tác ra Excel")
                .clientIp(clientIp)
                .build());

        return xlsx;
    }

    private static void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw BlueMoonException.badRequest("Khoảng thời gian không hợp lệ: từ ngày không được sau đến ngày");
        }
    }

    private static String normalizeLowerLike(String s) {
        if (s == null || s.isBlank()) return null;
        return "%" + s.trim().toLowerCase() + "%";
    }

    private static String normalizeUpperLike(String s) {
        if (s == null || s.isBlank()) return null;
        return "%" + s.trim().toUpperCase() + "%";
    }

    private static String normalizeUpperExact(String s) {
        if (s == null || s.isBlank()) return null;
        return s.trim().toUpperCase();
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
