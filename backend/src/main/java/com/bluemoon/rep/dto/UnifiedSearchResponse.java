package com.bluemoon.rep.dto;

import com.bluemoon.common.integration.FinanceSummaryQueryProvider.FinanceDebtSummary;
import com.bluemoon.common.integration.ParkingSummaryQueryProvider.ParkingVehicleSummary;
import com.bluemoon.common.integration.ResidencySummaryQueryProvider.ResidencySummary;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

/**
 * Kết quả Tra cứu tổng hợp nhiều phân hệ – UC-REP-002 (WBS 3.5.1).
 * Các phân mục không thuộc quyền của vai trò đang đăng nhập sẽ mang giá trị null và bị ẩn khỏi JSON (UC-REP-002 bước 4.2).
 */
@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UnifiedSearchResponse {

    private String query;
    /** NATIONAL_ID hoặc UNIT_CODE */
    private String queryType;
    private boolean found;
    private List<String> includedSections;
    private ResidencySummary residency;
    private FinanceDebtSummary finance;
    private ParkingVehicleSummary parking;
    private List<String> warnings;
}
