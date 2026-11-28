package com.bluemoon.hom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class TemporaryAbsenceRequest {

    @NotBlank(message = "Lý do tạm vắng không được để trống")
    @Size(max = 255)
    private String reason;

    @NotNull(message = "Ngày đi không được để trống")
    private LocalDate startDate;

    @NotNull(message = "Ngày về dự kiến không được để trống")
    private LocalDate expectedEndDate;
}
