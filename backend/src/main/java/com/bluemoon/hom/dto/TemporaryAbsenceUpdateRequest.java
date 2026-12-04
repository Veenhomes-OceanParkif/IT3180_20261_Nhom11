package com.bluemoon.hom.dto;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class TemporaryAbsenceUpdateRequest {

    @Size(max = 255)
    private String reason;

    private LocalDate expectedEndDate;

    /** Ghi nhận ngày về thực tế -> trả ResidenceType về PERMANENT_RESIDENCE. */
    private LocalDate actualEndDate;
}
