package com.bluemoon.prk.dto;

import com.bluemoon.prk.entity.VehicleStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * EN: Vehicle information returned to the client.
 * VI: Thông tin phương tiện trả về cho client.
 */
@Getter
@Builder
public class VehicleResponse {

    // EN: Vehicle primary key.
    // VI: Khóa chính của phương tiện.
    private Long id;

    // EN: Current version; send it back when updating this vehicle.
    // VI: Phiên bản hiện tại; gửi lại khi cập nhật phương tiện.
    private Long version;

    private Long unitId;

    // EN: Human-readable apartment code obtained through HOM.
    // VI: Mã căn hộ dễ đọc, lấy thông qua HOM.
    private String unitCode;

    private String plateNumber;

    private String vehicleTypeCode;

    private String brand;

    private String color;

    // EN: Current operational status, not a historical billing decision.
    // VI: Trạng thái hoạt động hiện tại, không phải kết luận tính phí quá khứ.
    private VehicleStatus status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    // EN: Optional informational warning; null when there is no warning.
    // VI: Cảnh báo thông tin tùy chọn; null nếu không có cảnh báo.
    private String warning;
}