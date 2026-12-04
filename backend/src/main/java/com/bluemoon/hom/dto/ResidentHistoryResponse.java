package com.bluemoon.hom.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Builder
public class ResidentHistoryResponse {

    private final Long id;
    private final Long residentId;
    private final String residentName;
    private final Long householdId;
    private final String householdCode;
    private final String eventType;
    private final String oldValue;
    private final String newValue;
    private final LocalDate occurredOn;
    private final String recordedBy;
    private final LocalDateTime createdAt;
}
