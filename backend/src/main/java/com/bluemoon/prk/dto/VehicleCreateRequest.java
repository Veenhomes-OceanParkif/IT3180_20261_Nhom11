package com.bluemoon.prk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * EN: Input for creating a vehicle — UC-PRK-001.
 * VI: Dữ liệu đầu vào để tạo phương tiện — UC-PRK-001.
 */
@Getter
@Setter
@NoArgsConstructor
public class VehicleCreateRequest {

    // EN: Apartment ID; the service checks existence through HOM.
    // VI: ID căn hộ; service kiểm tra tồn tại thông qua HOM.
    @NotNull(message = "Vui lòng chọn căn hộ")
    @Positive(message = "ID căn hộ phải lớn hơn 0")
    private Long unitId;

    // EN: Plate number; the service normalizes and checks duplicates.
    // VI: Biển số; service chuẩn hóa và kiểm tra trùng.
    @NotBlank(message = "Biển số xe không được để trống")
    @Size(max = 20, message = "Biển số xe không được vượt quá 20 ký tự")
    private String plateNumber;

    // EN: Vehicle type code; allowed codes must be agreed with FIN.
    // VI: Mã loại xe; các mã hợp lệ cần thống nhất với FIN.
    @NotBlank(message = "Loại xe không được để trống")
    @Size(max = 30, message = "Mã loại xe không được vượt quá 30 ký tự")
    private String vehicleTypeCode;

    // EN: Optional brand.
    // VI: Hãng xe, không bắt buộc.
    @Size(max = 100, message = "Hãng xe không được vượt quá 100 ký tự")
    private String brand;

    // EN: Optional color.
    // VI: Màu xe, không bắt buộc.
    @Size(max = 50, message = "Màu xe không được vượt quá 50 ký tự")
    private String color;

    /**
     * EN: Explicit confirmation if the apartment has no active household.
     *     The service must still query HOM and validate the apartment.
     * VI: Xác nhận rõ ràng khi căn hộ chưa có hộ gia đình đang hoạt động.
     *     Service vẫn phải truy vấn HOM và kiểm tra căn hộ.
     */
    private boolean confirmWithoutActiveHousehold;
}