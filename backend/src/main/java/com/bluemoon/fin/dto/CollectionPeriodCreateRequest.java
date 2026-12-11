package com.bluemoon.fin.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CollectionPeriodCreateRequest {

    @NotNull(message = "Loại khoản thu không được để trống")
    private Long feeTypeId;

    @NotBlank(message = "Mã kỳ thu không được để trống")
    @Size(max = 50, message = "Mã kỳ thu tối đa 50 ký tự")
    private String code;

    @NotBlank(message = "Tên kỳ thu không được để trống")
    @Size(max = 150, message = "Tên kỳ thu tối đa 150 ký tự")
    private String name;

    @NotNull(message = "Ngày bắt đầu không được để trống")
    private LocalDate startDate;

    @NotNull(message = "Ngày kết thúc không được để trống")
    private LocalDate endDate;

    @NotNull(message = "Hạn nộp không được để trống")
    private LocalDate dueDate;

    @Builder.Default
    private boolean openImmediately = false;

    @DecimalMin(value = "0.00", message = "Mức đóng mặc định phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Mức đóng mặc định tối đa 2 chữ số thập phân")
    private BigDecimal defaultAmount;

    @Size(max = 300, message = "Mô tả tối đa 300 ký tự")
    private String description;
}
