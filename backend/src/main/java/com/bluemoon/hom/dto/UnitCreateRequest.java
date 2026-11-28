package com.bluemoon.hom.dto;

import com.bluemoon.hom.entity.UnitType;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class UnitCreateRequest {

    @NotBlank(message = "Mã căn hộ không được để trống")
    @Size(max = 20, message = "Mã căn hộ tối đa 20 ký tự")
    private String unitCode;

    @NotNull(message = "Loại căn hộ không được để trống")
    private UnitType unitType;

    @NotNull(message = "Số tầng không được để trống")
    @Min(value = 1, message = "Số tầng phải là số nguyên dương")
    private Integer floorNumber;

    @NotNull(message = "Diện tích không được để trống")
    @DecimalMin(value = "0.01", message = "Diện tích phải lớn hơn 0")
    @Digits(integer = 8, fraction = 2, message = "Diện tích tối đa 2 chữ số thập phân")
    private BigDecimal areaM2;
}
