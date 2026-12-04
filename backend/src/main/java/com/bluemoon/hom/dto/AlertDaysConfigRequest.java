package com.bluemoon.hom.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AlertDaysConfigRequest {

    @NotNull(message = "Số ngày báo trước không được để trống")
    @Min(value = 1, message = "Số ngày báo trước phải là số nguyên dương")
    private Integer daysAhead;
}
