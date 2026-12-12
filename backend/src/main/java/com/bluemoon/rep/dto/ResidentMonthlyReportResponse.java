package com.bluemoon.rep.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * Phản hồi Báo cáo tổng hợp nhân khẩu và biến động theo tháng – UC-REP-003 (WBS 3.5.2, FR-REP-003).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResidentMonthlyReportResponse {

    private String reportType;
    private String reportTypeLabel;
    /** Chuẩn YYYY-MM, ví dụ 2026-11. */
    private String period;
    /** Chuẩn hiển thị MM/YYYY theo SRS, ví dụ 11/2026. */
    private String periodDisplay;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private LocalDate referenceDate;

    private boolean dataAvailable;
    private boolean empty;
    private String notice;
    private List<String> warnings;

    private AgeThresholdInfo ageThresholds;

    // 1. Tổng quan căn hộ & hộ gia đình
    private int totalActiveUnits;
    private int occupiedUnits;
    private int vacantUnits;
    private int totalActiveHouseholds;
    private int newHouseholdsInMonth;
    private int endedHouseholdsInMonth;

    // 2. Nhân khẩu theo giới tính & độ tuổi (UC-REP-003 & LC1)
    private int totalResidents;
    private int maleCount;
    private int femaleCount;
    private int otherGenderCount;
    private int childrenCount;
    private int workingAgeCount;
    private int seniorCount;

    // 3. Phân loại cư trú
    private int permanentResidenceCount;
    private int temporaryResidenceCount;
    private int temporaryAbsenceCount;

    // 4. Tổng hợp biến động trong tháng
    private ChangeSummary changeSummary;

    // 5. Chi tiết nhân khẩu & dòng sự kiện biến động trong kỳ
    private List<ResidentReportItem> residents;
    private List<MonthlyChangeItem> monthlyChanges;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AgeThresholdInfo {
        private int childMaxAge;
        private int workingMinAge;
        private int workingMaxAge;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChangeSummary {
        private int totalEvents;
        private int movedInCount;
        private int movedOutCount;
        private int deceasedCount;
        private int transferredCount;
        private int headChangedCount;
        private int temporaryResidenceCount;
        private int temporaryAbsenceCount;
        private int profileUpdatedCount;
        private String summaryText;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResidentReportItem {
        private Long residentId;
        private String fullName;
        private LocalDate dateOfBirth;
        private int age;
        private String ageGroup;
        private String gender;
        private String genderLabel;
        private String nationalId;
        private String unitCode;
        private Integer floorNumber;
        private String householdCode;
        private String relationshipToHead;
        private boolean head;
        private String residenceType;
        private String residenceTypeLabel;
        private LocalDate joinedOn;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthlyChangeItem {
        private Long historyId;
        private LocalDate occurredOn;
        private String eventType;
        private String eventTypeLabel;
        private Long residentId;
        private String residentName;
        private String nationalId;
        private Long householdId;
        private String householdCode;
        private String unitCode;
        private String oldValue;
        private String newValue;
        private String recordedBy;
    }
}
