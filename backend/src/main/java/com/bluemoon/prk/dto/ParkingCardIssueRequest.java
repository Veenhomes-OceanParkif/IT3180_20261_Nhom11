package com.bluemoon.prk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * EN: Input for issuing a parking card under an approved registration.
 * VI: Dữ liệu cấp thẻ xe theo một đăng ký đã được phê duyệt.
 */
@Getter
@Setter
@NoArgsConstructor
public class ParkingCardIssueRequest {

    // EN: The service derives vehicleId from this registration.
    // VI: Service lấy vehicleId từ đăng ký này.
    @NotNull(message = "Vui lòng chọn đăng ký phương tiện")
    @Positive(message = "ID đăng ký phải lớn hơn 0")
    private Long registrationId;

    // EN: Uniqueness and normalization are checked during issuance.
    // VI: Tính duy nhất và chuẩn hóa được kiểm tra khi cấp thẻ.
    @NotBlank(message = "Số thẻ không được để trống")
    @Size(max = 50, message = "Số thẻ không được vượt quá 50 ký tự")
    private String cardNumber;
}