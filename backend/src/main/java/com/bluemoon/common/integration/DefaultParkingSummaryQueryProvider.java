package com.bluemoon.common.integration;

import java.util.List;

/**
 * Bean mặc định trả về trạng thái chờ kết nối khi phân hệ PRK chưa được hợp nhất.
 */
public class DefaultParkingSummaryQueryProvider implements ParkingSummaryQueryProvider {

    @Override
    public ParkingVehicleSummary getVehicleSummary(Long unitId) {
        return new ParkingVehicleSummary(
                false,
                0,
                List.of(),
                "Dữ liệu phương tiện từ phân hệ Bãi xe (PRK) chưa được kết nối"
        );
    }
}
