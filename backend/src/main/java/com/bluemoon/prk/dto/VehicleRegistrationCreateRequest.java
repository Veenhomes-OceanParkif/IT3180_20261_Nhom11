package com.bluemoon.prk.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * EN: Input for submitting a registration for an existing vehicle.
 * VI: Dữ liệu tiếp nhận đăng ký cho một phương tiện đã tồn tại.
 */
@Getter
@Setter
@NoArgsConstructor
public class VehicleRegistrationCreateRequest {

    // EN: The service checks that the vehicle exists.
    // VI: Service kiểm tra phương tiện có tồn tại.
    @NotNull(message = "Vui lòng chọn phương tiện")
    @Positive(message = "ID phương tiện phải lớn hơn 0")
    private Long vehicleId;

    // EN: PENDING status and submitting staff are assigned by the server.
    // VI: Trạng thái PENDING và người tiếp nhận do server xác định.
}