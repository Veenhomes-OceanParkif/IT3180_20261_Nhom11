package com.bluemoon.hom.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class EndHouseholdRequest {

    @NotNull(message = "Ngày kết thúc cư trú không được để trống")
    private LocalDate endedOn;

    @Size(max = 255, message = "Lý do tối đa 255 ký tự")
    private String reason;
}
