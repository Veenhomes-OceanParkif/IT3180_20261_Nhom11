package com.bluemoon.hom.dto;

import com.bluemoon.hom.entity.Gender;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class HouseholdCreateRequest {

    @NotNull(message = "Căn hộ (unitId) không được để trống")
    private Long unitId;

    @NotBlank(message = "Mã hộ gia đình không được để trống")
    @Size(max = 30, message = "Mã hộ gia đình tối đa 30 ký tự")
    private String householdCode;

    @NotNull(message = "Ngày bắt đầu cư trú không được để trống")
    private LocalDate startedOn;

    /** Tùy chọn: gắn một nhân khẩu ACTIVE sẵn có (chưa ở hộ ACTIVE nào khác) làm chủ hộ. */
    private Long existingHeadResidentId;

    /** Thông tin chủ hộ mới (bắt buộc nếu không truyền existingHeadResidentId). */
    @Valid
    private HeadResidentRequest head;

    @Getter
    @Setter
    public static class HeadResidentRequest {
        @NotBlank(message = "Họ tên chủ hộ không được để trống")
        @Size(max = 150, message = "Họ tên tối đa 150 ký tự")
        private String fullName;

        @NotNull(message = "Ngày sinh chủ hộ không được để trống")
        @PastOrPresent(message = "Ngày sinh không được ở tương lai")
        private LocalDate dateOfBirth;

        @NotNull(message = "Giới tính chủ hộ không được để trống")
        private Gender gender;

        @NotBlank(message = "CCCD/CMND của chủ hộ không được để trống")
        private String nationalId;

        @NotBlank(message = "Số điện thoại chủ hộ không được để trống")
        @Pattern(regexp = "^\\d{10}$", message = "Số điện thoại chủ hộ phải gồm đúng 10 chữ số")
        private String phone;

        @Email(message = "Email chủ hộ không đúng định dạng")
        @Size(max = 150, message = "Email tối đa 150 ký tự")
        private String email;

        @Size(max = 150)
        private String hometown;

        @Size(max = 100)
        private String occupation;
    }
}
