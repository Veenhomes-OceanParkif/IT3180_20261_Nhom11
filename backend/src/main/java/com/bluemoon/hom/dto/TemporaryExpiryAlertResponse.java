package com.bluemoon.hom.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

@Getter
@Builder
public class TemporaryExpiryAlertResponse {

    private final Long recordId;
    private final Long membershipId;
    private final Long residentId;
    private final String residentName;
    private final Long householdId;
    private final String householdCode;
    private final Long unitId;
    private final String unitCode;
    /** TEMPORARY_RESIDENCE hoặc TEMPORARY_ABSENCE. */
    private final String recordType;
    /** "Tạm trú" hoặc "Tạm vắng". */
    private final String recordTypeLabel;
    private final LocalDate startDate;
    private final LocalDate expiryDate;
    /** Số ngày còn lại; âm nếu đã quá hạn. */
    private final long daysRemaining;
    private final boolean expired;
}
