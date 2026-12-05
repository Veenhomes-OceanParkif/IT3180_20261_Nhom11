package com.bluemoon.fin.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Yêu cầu kết thúc hiệu lực chính sách tính phí – UC-FIN-002 LC1.
 */
@Getter
@Setter
public class EndFeePolicyRequest {

    @NotNull(message = "Ngày kết thúc hiệu lực không được để trống")
    private LocalDate effectiveTo;

    @Size(max = 300, message = "Ghi chú tối đa 300 ký tự")
    private String note;
}
