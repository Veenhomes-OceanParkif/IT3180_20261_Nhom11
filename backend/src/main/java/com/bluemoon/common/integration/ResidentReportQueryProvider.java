package com.bluemoon.common.integration;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Cổng truy vấn chỉ đọc dữ liệu tổng hợp nhân khẩu và biến động theo tháng từ phân hệ HOM
 * phục vụ UC-REP-003 & UC-REP-004 (WBS 3.5.2, BR-REP-001).
 */
public interface ResidentReportQueryProvider {

    record ResidentSnapshotItem(
            Long residentId,
            String fullName,
            LocalDate dateOfBirth,
            String gender,
            String fullNationalId,
            String maskedNationalId,
            String phone,
            String hometown,
            String occupation,
            Long unitId,
            String unitCode,
            Integer floorNumber,
            Long householdId,
            String householdCode,
            String relationshipToHead,
            boolean head,
            String residenceType,
            LocalDate joinedOn
    ) {}

    record ResidentChangeEventItem(
            Long historyId,
            LocalDate occurredOn,
            String eventType,
            Long residentId,
            String residentName,
            String maskedNationalId,
            String fullNationalId,
            Long householdId,
            String householdCode,
            String unitCode,
            String oldValue,
            String newValue,
            String recordedBy
    ) {}

    record MonthlyResidencySnapshot(
            boolean dataAvailable,
            LocalDate periodStart,
            LocalDate periodEnd,
            LocalDate referenceDate,
            int totalActiveUnits,
            int occupiedUnits,
            int vacantUnits,
            int totalActiveHouseholds,
            int newHouseholdsInMonth,
            int endedHouseholdsInMonth,
            List<ResidentSnapshotItem> activeResidents,
            List<ResidentChangeEventItem> monthlyChanges,
            String warning
    ) {}

    /**
     * Tổng hợp bức tranh cư trú tại kỳ tháng {@code period} và danh sách biến động phát sinh trong tháng.
     */
    MonthlyResidencySnapshot queryMonthlySnapshot(YearMonth period);
}
