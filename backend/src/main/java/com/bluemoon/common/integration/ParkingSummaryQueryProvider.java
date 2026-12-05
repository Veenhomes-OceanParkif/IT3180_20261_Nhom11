package com.bluemoon.common.integration;

import java.util.List;

/**
 * Cổng truy vấn chỉ đọc danh sách phương tiện của phân hệ PRK dành cho Tra cứu tổng hợp (UC-REP-002, BR-REP-001).
 * Khi phân hệ PRK hợp nhất, tạo một bean @Service triển khai interface này để ghi đè mặc định.
 */
public interface ParkingSummaryQueryProvider {

    record VehicleItem(
            Long vehicleId,
            String plateNumber,
            String vehicleType,
            String brand,
            String color,
            String registrationStatus,
            String cardNumber
    ) {}

    record ParkingVehicleSummary(
            boolean dataAvailable,
            int activeVehicleCount,
            List<VehicleItem> vehicles,
            String warning
    ) {}

    ParkingVehicleSummary getVehicleSummary(Long unitId);
}
