package com.bluemoon.hom.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

@Getter
@Builder
public class HeadAssignmentResponse {
    private final Long id;
    private final Long residentId;
    private final String residentName;
    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final String changedBy;
    private final String reason;
}
