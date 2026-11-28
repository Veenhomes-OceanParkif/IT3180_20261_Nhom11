package com.bluemoon.common.integration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Interface truy vấn dữ liệu HOM dành cho các module khác (FIN / PRK / REP).
 * Chỉ đọc, không lộ entity; các module khác KHÔNG được truy cập bảng của HOM.
 */
public interface HouseholdQueryService {

    /** Thông tin tối thiểu của một Unit. */
    record UnitInfo(Long unitId, String unitCode, String unitType, int floorNumber, BigDecimal areaM2, boolean active) {}

    /** Hộ đang cư trú (ACTIVE) tại một Unit vào một ngày cụ thể. */
    record ActiveHouseholdInfo(Long householdId, String householdCode, Long unitId, String unitCode,
                               String unitType, BigDecimal areaM2, LocalDate startedOn) {}

    Optional<UnitInfo> findUnit(Long unitId);

    boolean unitExists(Long unitId);

    /** Hộ ACTIVE của Unit tại ngày chốt (hộ bắt đầu ≤ ngày và chưa kết thúc hoặc kết thúc ≥ ngày). */
    Optional<ActiveHouseholdInfo> findActiveHouseholdOfUnit(Long unitId, LocalDate asOf);

    /** Danh sách mọi Unit có hộ ACTIVE tại ngày chốt (phục vụ FIN sinh nghĩa vụ thu, BR-FIN-017). */
    List<ActiveHouseholdInfo> findAllActiveHouseholds(LocalDate asOf);
}
