package com.bluemoon.hom.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Builder
public class TemporaryRecordsResponse {

    private final Long membershipId;
    private final Long residentId;
    private final String residentName;
    private final String currentResidenceType;
    private final List<TemporaryResidenceItem> temporaryResidences;
    private final List<TemporaryAbsenceItem> temporaryAbsences;

    @Getter
    @Builder
    public static class TemporaryResidenceItem {
        private final Long id;
        private final Long membershipId;
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final String note;
    }

    @Getter
    @Builder
    public static class TemporaryAbsenceItem {
        private final Long id;
        private final Long membershipId;
        private final String reason;
        private final LocalDate startDate;
        private final LocalDate expectedEndDate;
        private final LocalDate actualEndDate;
    }
}
