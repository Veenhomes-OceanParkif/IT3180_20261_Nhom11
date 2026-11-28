package com.bluemoon.hom.dto;

import com.bluemoon.hom.entity.UnitType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UnitResponse {

    private final Long id;
    private final String unitCode;
    private final UnitType unitType;
    private final Integer floorNumber;
    private final BigDecimal areaM2;
    private final boolean active;

    /** Trạng thái suy ra từ Household ACTIVE (BR-HOM-004): true = "Đang ở", false = "Trống". */
    private final boolean occupied;
    private final String occupancyStatus;
    private final Long currentHouseholdId;
    private final String currentHouseholdCode;
    private final String currentHeadName;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    /** Chỉ có khi gọi API chi tiết Unit. */
    private final List<UnitPartyResponse> activeParties;
    private final HouseholdResponse currentHousehold;
    private final String warning;
}
