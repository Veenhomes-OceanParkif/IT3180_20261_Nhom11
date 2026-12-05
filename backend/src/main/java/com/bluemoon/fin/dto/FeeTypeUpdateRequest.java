package com.bluemoon.fin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FeeTypeUpdateRequest {

    @NotBlank(message = "Tên khoản thu không được để trống")
    @Size(max = 150, message = "Tên khoản thu tối đa 150 ký tự")
    private String name;

    @Size(max = 300, message = "Mô tả tối đa 300 ký tự")
    private String description;
}
