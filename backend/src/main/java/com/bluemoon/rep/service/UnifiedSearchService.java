package com.bluemoon.rep.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.FinanceSummaryQueryProvider;
import com.bluemoon.common.integration.FinanceSummaryQueryProvider.FinanceDebtSummary;
import com.bluemoon.common.integration.ParkingSummaryQueryProvider;
import com.bluemoon.common.integration.ParkingSummaryQueryProvider.ParkingVehicleSummary;
import com.bluemoon.common.integration.ResidencySummaryQueryProvider;
import com.bluemoon.common.integration.ResidencySummaryQueryProvider.ResidencySummary;
import com.bluemoon.rep.dto.UnifiedSearchResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Nghiệp vụ Tra cứu tổng hợp nhiều module – UC-REP-002 (WBS 3.5.1, BR-REP-001, BR-REP-003).
 * Chỉ đọc dữ liệu qua Query Provider của từng phân hệ sở hữu, lọc phạm vi hiển thị theo System Role
 * và cô lập lỗi từng phần khi một phân hệ phụ trợ chưa sẵn sàng.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UnifiedSearchService {

    public static final String SECTION_RESIDENCY = "RESIDENCY";
    public static final String SECTION_FINANCE   = "FINANCE";
    public static final String SECTION_PARKING   = "PARKING";

    private static final Pattern DIGITS_ONLY = Pattern.compile("^\\d+$");
    private static final Pattern NATIONAL_ID_PATTERN = Pattern.compile("^(\\d{9}|\\d{12})$");
    private static final long SLA_WARN_THRESHOLD_MS = 2_000L;

    private final ResidencySummaryQueryProvider residencyQueryProvider;
    private final FinanceSummaryQueryProvider financeQueryProvider;
    private final ParkingSummaryQueryProvider parkingQueryProvider;

    @Value("${app.hom.unit-code-regex:^[A-Z]\\d{3,4}$}")
    private String unitCodeRegex;

    // Không mở @Transactional bao ngoài 3 phân hệ độc lập để tránh giữ 2 JDBC connection đồng thời
    // khi provider con dùng REQUIRES_NEW (gây connection pool deadlock ở tải >= 10 CCU).
    public UnifiedSearchResponse search(String rawQuery, String actorRole) {
        long startNs = System.nanoTime();
        if (rawQuery == null || rawQuery.isBlank()) {
            throw BlueMoonException.badRequest("Vui lòng nhập số CCCD/CMND hoặc mã căn hộ cần tra cứu");
        }

        String trimmed = rawQuery.trim();
        boolean isDigits = DIGITS_ONLY.matcher(trimmed).matches();
        String normalizedQuery;
        String queryType;

        if (isDigits) {
            if (!NATIONAL_ID_PATTERN.matcher(trimmed).matches()) {
                throw BlueMoonException.badRequest(
                        "Số CCCD/CMND tra cứu không hợp lệ: phải gồm đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)");
            }
            normalizedQuery = trimmed;
            queryType = "NATIONAL_ID";
        } else {
            normalizedQuery = trimmed.toUpperCase();
            if (!Pattern.matches(unitCodeRegex, normalizedQuery)) {
                throw BlueMoonException.badRequest(
                        "Mã căn hộ '" + normalizedQuery + "' không đúng định dạng cấu hình (ví dụ: A1205) hoặc CCCD không hợp lệ");
            }
            queryType = "UNIT_CODE";
        }

        List<String> includedSections = resolveIncludedSections(actorRole);
        List<String> warnings = new ArrayList<>();

        Optional<ResidencySummary> residencyOpt = fetchResidency(queryType, normalizedQuery, actorRole, warnings);
        if (residencyOpt.isEmpty()) {
            checkSla(startNs, normalizedQuery, actorRole);
            return UnifiedSearchResponse.builder()
                    .query(maskQueryIfNeeded(queryType, normalizedQuery, actorRole))
                    .queryType(queryType)
                    .found(false)
                    .includedSections(includedSections)
                    .warnings(warnings.isEmpty() ? null : warnings)
                    .build();
        }

        ResidencySummary residency = residencyOpt.get();
        FinanceDebtSummary finance = null;
        ParkingVehicleSummary parking = null;

        if (includedSections.contains(SECTION_FINANCE)) {
            finance = fetchFinanceSafely(residency.unitId(), residency.householdId(), warnings);
        }
        if (includedSections.contains(SECTION_PARKING)) {
            parking = fetchParkingSafely(residency.unitId(), warnings);
        }

        checkSla(startNs, normalizedQuery, actorRole);

        return UnifiedSearchResponse.builder()
                .query(maskQueryIfNeeded(queryType, normalizedQuery, actorRole))
                .queryType(queryType)
                .found(true)
                .includedSections(includedSections)
                .residency(residency)
                .finance(finance)
                .parking(parking)
                .warnings(warnings.isEmpty() ? null : warnings)
                .build();
    }

    private Optional<ResidencySummary> fetchResidency(String queryType,
                                                      String normalizedQuery,
                                                      String actorRole,
                                                      List<String> warnings) {
        try {
            return "NATIONAL_ID".equals(queryType)
                    ? residencyQueryProvider.findByNationalId(normalizedQuery, actorRole)
                    : residencyQueryProvider.findByUnitCode(normalizedQuery, actorRole);
        } catch (BlueMoonException bme) {
            throw bme;
        } catch (Exception ex) {
            log.error("[REP] Phân hệ HOM không phản hồi khi tra cứu '{}': {}", normalizedQuery, ex.getMessage(), ex);
            warnings.add("Phân hệ Cư trú (HOM) tạm thời không phản hồi");
            return Optional.empty();
        }
    }

    private FinanceDebtSummary fetchFinanceSafely(Long unitId, Long householdId, List<String> warnings) {
        if (unitId == null && householdId == null) {
            return new FinanceDebtSummary(true, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, List.of(), null);
        }
        try {
            FinanceDebtSummary summary = financeQueryProvider.getDebtSummary(unitId, householdId);
            if (!summary.dataAvailable() && summary.warning() != null && !summary.warning().isBlank()) {
                warnings.add(summary.warning());
            }
            return summary;
        } catch (Exception ex) {
            log.warn("[REP] Phân hệ FIN gặp lỗi khi tra cứu công nợ (unitId={}, householdId={}): {}",
                    unitId, householdId, ex.getMessage());
            String msg = "Phân hệ Thu phí (FIN) không phản hồi, không thể tải thông tin công nợ";
            warnings.add(msg);
            return new FinanceDebtSummary(false, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, List.of(), msg);
        }
    }

    private ParkingVehicleSummary fetchParkingSafely(Long unitId, List<String> warnings) {
        if (unitId == null) {
            return new ParkingVehicleSummary(true, 0, List.of(), null);
        }
        try {
            ParkingVehicleSummary summary = parkingQueryProvider.getVehicleSummary(unitId);
            if (!summary.dataAvailable() && summary.warning() != null && !summary.warning().isBlank()) {
                warnings.add(summary.warning());
            }
            return summary;
        } catch (Exception ex) {
            log.warn("[REP] Phân hệ PRK gặp lỗi khi tra cứu phương tiện (unitId={}): {}", unitId, ex.getMessage());
            String msg = "Phân hệ Phương tiện (PRK) không phản hồi, không thể tải danh sách xe";
            warnings.add(msg);
            return new ParkingVehicleSummary(false, 0, List.of(), msg);
        }
    }

    /**
     * Xác định các phân mục được phép hiển thị theo System Role (UC-REP-002 LC1 & bước 4.2):
     * - ADMIN: Cư trú + Công nợ + Phương tiện
     * - RESIDENT_MANAGER: Cư trú + Phương tiện (ẩn Công nợ)
     * - ACCOUNTANT: Cư trú (che CCCD) + Công nợ (ẩn Phương tiện)
     */
    static List<String> resolveIncludedSections(String actorRole) {
        if ("ADMIN".equals(actorRole)) {
            return List.of(SECTION_RESIDENCY, SECTION_FINANCE, SECTION_PARKING);
        }
        if ("RESIDENT_MANAGER".equals(actorRole)) {
            return List.of(SECTION_RESIDENCY, SECTION_PARKING);
        }
        if ("ACCOUNTANT".equals(actorRole)) {
            return List.of(SECTION_RESIDENCY, SECTION_FINANCE);
        }
        return List.of(SECTION_RESIDENCY);
    }

    private static String maskQueryIfNeeded(String queryType, String query, String actorRole) {
        if ("NATIONAL_ID".equals(queryType) && "ACCOUNTANT".equals(actorRole) && query.length() >= 4) {
            return "****" + query.substring(query.length() - 4);
        }
        return query;
    }

    private void checkSla(long startNs, String query, String actorRole) {
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        if (elapsedMs > SLA_WARN_THRESHOLD_MS) {
            log.warn("[REP-SLA] Tra cứu tổng hợp '{}' (role={}) mất {} ms (> {} ms)",
                    query, actorRole, elapsedMs, SLA_WARN_THRESHOLD_MS);
        }
    }
}
