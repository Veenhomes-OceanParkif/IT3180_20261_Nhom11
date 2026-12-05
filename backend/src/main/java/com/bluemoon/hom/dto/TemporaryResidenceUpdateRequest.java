package com.bluemoon.hom.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class TemporaryResidenceUpdateRequest {

    @NotNull(message = "Ngày bắt đầu tạm trú không được để trống")
    private LocalDate startDate;

    @NotNull(message = "Ngày kết thúc tạm trú không được để trống")
    private LocalDate endDate;

    @Size(max = 255)
    private String note;

    /** Nếu true: kết thúc sớm và trả ResidenceType về PERMANENT_RESIDENCE. */
    private boolean endEarly;
}
