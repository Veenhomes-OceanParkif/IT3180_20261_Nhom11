package com.bluemoon.hrm.dto;

import com.bluemoon.hrm.entity.EmploymentStatus;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class EmployeeCreateRequest {

    @NotBlank(message = "Mã nhân viên không được để trống")
    @Size(max = 20, message = "Mã nhân viên tối đa 20 ký tự")
    private String employeeCode;

    @NotBlank(message = "Họ tên không được để trống")
    @Size(max = 150, message = "Họ tên tối đa 150 ký tự")
    private String fullName;

    @NotNull(message = "Ngày sinh không được để trống")
    @PastOrPresent(message = "Ngày sinh không được ở tương lai")
    private LocalDate dateOfBirth;

    @NotBlank(message = "CCCD/CMND không được để trống")
    @Pattern(regexp = "\\d{9}|\\d{12}", message = "CCCD/CMND phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)")
    private String nationalId;

    @NotBlank(message = "Số điện thoại không được để trống")
    @Pattern(regexp = "\\d{10}", message = "Số điện thoại phải đúng 10 chữ số")
    private String phone;

    @Email(message = "Email không đúng định dạng")
    @Size(max = 150, message = "Email tối đa 150 ký tự")
    private String email;

    @NotNull(message = "Bộ phận không được để trống")
    private Long departmentId;

    @NotNull(message = "Chức danh không được để trống")
    private Long jobPositionId;

    /** Mặc định WORKING nếu không gửi. */
    private EmploymentStatus status;

    private LocalDate hiredOn;
}