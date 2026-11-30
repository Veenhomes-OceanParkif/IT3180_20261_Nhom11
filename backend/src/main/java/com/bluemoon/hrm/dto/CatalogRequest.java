package com.bluemoon.hrm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CatalogRequest {

    @NotBlank(message = "Mã không được để trống")
    @Size(max = 30, message = "Mã tối đa 30 ký tự")
    private String code;

    @NotBlank(message = "Tên không được để trống")
    @Size(max = 100, message = "Tên tối đa 100 ký tự")
    private String name;
}