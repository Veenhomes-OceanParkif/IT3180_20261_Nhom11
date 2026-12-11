package com.bluemoon.prk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDate;
/**
 * EN: Input for replacing editable vehicle details.
 *     All required fields must be supplied, even if unchanged.
 * VI: Dữ liệu thay thế các thông tin xe được phép chỉnh sửa.
 *     Phải gửi đủ các trường bắt buộc, kể cả khi không thay đổi.
 */
@Getter
@Setter
@NoArgsConstructor
public class VehicleUpdateRequest {

    // EN: Version returned by the last vehicle read.
    //     The service compares it with the stored version.
    // VI: Phiên bản nhận được khi đọc thông tin xe gần nhất.
    //     Service so sánh với phiên bản đang lưu.
    @NotNull(message = "Thiếu phiên bản dữ liệu phương tiện")
    @PositiveOrZero(message = "Phiên bản dữ liệu không được âm")
    private Long version;

    @NotBlank(message = "Biển số xe không được để trống")
    @Size(max = 20, message = "Biển số xe không được vượt quá 20 ký tự")
    private String plateNumber;

    // EN: Changing the type must not alter existing FIN billing snapshots.
    // VI: Đổi loại xe không được làm thay đổi snapshot khoản thu đã có ở FIN.
    @NotBlank(message = "Loại xe không được để trống")
    @Size(max = 30, message = "Mã loại xe không được vượt quá 30 ký tự")
    private String vehicleTypeCode;

    // EN: Null or blank clears this optional value after normalization.
    // VI: Null hoặc chuỗi trống sẽ xóa giá trị tùy chọn sau khi chuẩn hóa.
    @Size(max = 100, message = "Hãng xe không được vượt quá 100 ký tự")
    private String brand;

    @Size(max = 50, message = "Màu xe không được vượt quá 50 ký tự")
    private String color;

    // EN: Date from which the updated details apply.
    //  The service validates backdated and future-dated changes.
    // VI: Ngày thông tin cập nhật bắt đầu có hiệu lực.
    // Service kiểm tra thay đổi hồi tố và thay đổi trong tương lai.
    @NotNull(message = "Vui lòng nhập ngày hiệu lực")
    private LocalDate effectiveOn;
}