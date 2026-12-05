package com.bluemoon.common.integration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Cổng truy vấn chỉ đọc dữ liệu cư trú của phân hệ HOM dành cho phân hệ Báo cáo & Tra cứu tổng hợp (UC-REP-002, BR-REP-001).
 */
public interface ResidencySummaryQueryProvider {

    record MemberItem(
            Long residentId,
            String fullName,
            String relationshipToHead,
            String residenceType,
            String lifecycleStatus,
            String nationalId,
            boolean head
    ) {}

    record MatchedResidentInfo(
            Long residentId,
            String fullName,
            String nationalId,
            String lifecycleStatus
    ) {}

    record ResidencySummary(
            Long unitId,
            String unitCode,
            String unitType,
            Integer floorNumber,
            BigDecimal areaM2,
            Boolean unitActive,
            String occupancyStatus,
            Long householdId,
            String householdCode,
            String householdStatus,
            LocalDate householdStartedOn,
            Long headResidentId,
            String headFullName,
            int activeMemberCount,
            List<MemberItem> members,
            MatchedResidentInfo matchedResident
    ) {}

    /** Tra cứu tổng hợp cư trú theo mã căn hộ chuẩn hóa (in hoa). */
    Optional<ResidencySummary> findByUnitCode(String unitCode, String actorRole);

    /** Tra cứu tổng hợp cư trú theo số CCCD (12 số) hoặc CMND (9 số) khớp chính xác. */
    Optional<ResidencySummary> findByNationalId(String nationalId, String actorRole);
}
