package com.bluemoon.hom.dto;

import com.bluemoon.hom.entity.HouseholdStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HouseholdResponse {

    private final Long id;
    private final String householdCode;
    private final Long unitId;
    private final String unitCode;
    private final Integer floorNumber;
    private final BigDecimal areaM2;
    private final HouseholdStatus status;
    private final LocalDate startedOn;
    private final LocalDate endedOn;

    private final Long currentHeadResidentId;
    private final String currentHeadName;
    private final String currentHeadPhone;
    private final String currentHeadEmail;
    /** True nếu hộ ACTIVE nhưng hiện chưa có chủ hộ hiệu lực (UC-HOM-004 LC1). */
    private final boolean missingHead;
    private final Integer activeMemberCount;

    /** Cảnh báo khi hộ đang thiếu chủ hộ (UC-HOM-004 LC1) hoặc khi kết thúc hộ vẫn còn công nợ (BR-FIN-007). */
    private final String warning;

    /** Chỉ có khi gọi API chi tiết hộ. */
    private final List<ResidentResponse> members;
    private final List<HeadAssignmentResponse> headHistory;
}
