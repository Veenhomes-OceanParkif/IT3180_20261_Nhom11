package com.bluemoon.fin.dto;

import com.bluemoon.fin.entity.CalculationMethod;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Bản xem trước trước khi sinh nghĩa vụ thu (UC-FIN-004 bước 5).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GenerateChargesPreviewResponse {
    private Long collectionPeriodId;
    private String collectionPeriodCode;
    private String collectionPeriodName;
    private String feeTypeCode;
    private String feeTypeName;
    private int totalActiveHouseholds;
    private int toGenerateCount;
    private int skippedExistingCount;
    private int skippedNoVehicleCount;
    private BigDecimal totalAmountDue;
    private List<PreviewItem> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PreviewItem {
        private Long householdId;
        private String householdCode;
        private Long unitId;
        private String unitCode;
        private String unitType;
        private CalculationMethod calculationMethod;
        private BigDecimal unitPriceSnapshot;
        private BigDecimal areaM2Snapshot;
        private BigDecimal quantitySnapshot;
        private List<ParkingChargeLineResponse> parkingItems;
        private BigDecimal amountDue;
        private boolean alreadyExists;
    }
}
