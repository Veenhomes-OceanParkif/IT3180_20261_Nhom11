package com.bluemoon.common.integration;

import java.time.LocalDate;
import java.util.List;

/**
 * Cổng chỉ đọc do phân hệ PRK cung cấp cho FIN: danh sách phương tiện đủ điều kiện tính phí gửi xe
 * tại ngày chốt kỳ (UC-PRK-004, FR-PRK-005, BR-PRK-004).
 * PRK không tạo nghĩa vụ thu, không nhận thanh toán (BR-PRK-001); việc đó thuộc FIN.
 */
public interface BillableVehicleProvider {

    record BillableVehicle(Long vehicleId, Long unitId, String plateNumber, String vehicleTypeCode, Long registrationId) { }

    /**
     * Xe ACTIVE có đăng ký APPROVED hiệu lực tại ngày chốt và thuộc Unit có Household ACTIVE (BR-PRK-004).
     * Gọi lại cùng ngày chốt trả cùng kết quả (idempotent).
     */
    List<BillableVehicle> findBillableVehicles(LocalDate cutoffDate);

    /** Như trên nhưng chỉ của một căn hộ (dùng khi sinh nghĩa vụ từng hộ). */
    List<BillableVehicle> findBillableVehiclesOfUnit(Long unitId, LocalDate cutoffDate);
}
