package com.bluemoon.fin.dto;

import com.bluemoon.fin.entity.FeeCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FeeTypeCreateRequest {

    @NotBlank(message = "Mã khoản thu không được để trống")
    @Size(max = 30, message = "Mã khoản thu tối đa 30 ký tự")
    private String code;

    @NotBlank(message = "Tên khoản thu không được để trống")
    @Size(max = 150, message = "Tên khoản thu tối đa 150 ký tự")
    private String name;

    @NotNull(message = "Nhóm khoản thu không được để trống")
    private FeeCategory category;

    @NotNull(message = "Tính chất bắt buộc / tự nguyện không được để trống")
    private Boolean mandatory;

    @Size(max = 300, message = "Mô tả tối đa 300 ký tự")
    private String description;
}
