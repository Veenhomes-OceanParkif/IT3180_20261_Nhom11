package com.bluemoon.hom.dto;

import com.bluemoon.hom.entity.Gender;
import com.bluemoon.hom.entity.ResidenceType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class ResidentCreateRequest {

    @NotBlank(message = "Họ tên không được để trống")
    @Size(max = 150, message = "Họ tên tối đa 150 ký tự")
    private String fullName;

    @NotNull(message = "Ngày sinh không được để trống")
    @PastOrPresent(message = "Ngày sinh không được ở tương lai")
    private LocalDate dateOfBirth;

    @NotNull(message = "Giới tính không được để trống")
    private Gender gender;

    /** Có thể để trống đối với trẻ em (BR-HOM-007). Nếu có phải 9 hoặc 12 chữ số. */
    private String nationalId;

    @Size(max = 150)
    private String hometown;

    @Size(max = 100)
    private String occupation;

    @Pattern(regexp = "^$|^\\d{10}$", message = "Số điện thoại phải gồm đúng 10 chữ số")
    private String phone;

    @Email(message = "Email không đúng định dạng")
    @Size(max = 150, message = "Email tối đa 150 ký tự")
    private String email;

    @NotBlank(message = "Quan hệ với chủ hộ không được để trống")
    @Size(max = 50)
    private String relationshipToHead;

    @NotNull(message = "Loại cư trú không được để trống")
    private ResidenceType residenceType;

    private LocalDate joinedOn;

    /** Bắt buộc khi residenceType == TEMPORARY_RESIDENCE (UC-HOM-005 bước 4). */
    @Valid
    private TemporaryResidenceRequest temporaryResidence;

    /** Bắt buộc khi residenceType == TEMPORARY_ABSENCE (UC-HOM-005 bước 4). */
    @Valid
    private TemporaryAbsenceRequest temporaryAbsence;
}
