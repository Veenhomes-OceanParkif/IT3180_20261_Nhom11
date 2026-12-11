package com.bluemoon.fin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentVoidRequest {

    @NotBlank(message = "Lý do hủy giao dịch không được để trống")
    @Size(max = 300, message = "Lý do hủy tối đa 300 ký tự")
    private String reason;
}
