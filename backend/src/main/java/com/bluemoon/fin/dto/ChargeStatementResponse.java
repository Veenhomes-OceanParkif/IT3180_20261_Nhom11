package com.bluemoon.fin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Bảng kê / thông báo thu phí của một kỳ thu – UC-FIN-008 (WBS 3.2.8).
 * Số liệu lấy từ snapshot của Household Charge nên không đổi khi Fee Policy thay đổi (BR-FIN-005).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChargeStatementResponse {

    private Long collectionPeriodId;
    private String collectionPeriodCode;
    private String collectionPeriodName;
    private String feeTypeName;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDate dueDate;

    private int householdCount;
    private BigDecimal totalAmountDue;
    private BigDecimal totalAmountPaid;
    private BigDecimal totalRemaining;

    private List<HouseholdStatement> statements;

    /** Hộ được yêu cầu nhưng không có nghĩa vụ trong kỳ (UC-FIN-008 4.1) – bỏ qua và liệt kê. */
    private List<String> skippedHouseholds;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class HouseholdStatement {
        private Long householdId;
        private String householdCode;
        private Long unitId;
        private String unitCode;
        private List<Line> lines;
        private BigDecimal totalDue;
        private BigDecimal totalPaid;
        private BigDecimal totalRemaining;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Line {
        private Long chargeId;
        private String feeTypeName;
        /** Công thức hiển thị, ví dụ "85,50 m² × 7.000 = 598.500". */
        private String formula;
        /** Immutable vehicle-level snapshots; these are details, not additional charges. */
        @Builder.Default
        private List<ParkingChargeLineResponse> parkingItems = List.of();
        /** True for pre-Phase-6 PER_VEHICLE charges without vehicle snapshots. */
        private boolean parkingDetailsUnavailable;
        /** Compatibility with FIN-008 clients; same stored snapshots as parkingItems. */
        @Builder.Default
        private List<VehicleItem> items = List.of();
        private BigDecimal amountDue;
        private BigDecimal amountPaid;
        private BigDecimal remaining;
        private String status;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class VehicleItem {
        private String plateNumber;
        private String vehicleTypeCode;
        private BigDecimal unitPrice;
        private BigDecimal amount;
    }
}
