package com.bluemoon.hom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class HouseholdUpdateRequest {

    @NotBlank(message = "Mã hộ gia đình không được để trống")
    @Size(max = 30, message = "Mã hộ gia đình tối đa 30 ký tự")
    private String householdCode;

    @NotNull(message = "Ngày bắt đầu cư trú không được để trống")
    private LocalDate startedOn;
}
