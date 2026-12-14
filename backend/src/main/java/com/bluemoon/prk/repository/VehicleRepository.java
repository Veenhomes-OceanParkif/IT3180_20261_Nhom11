package com.bluemoon.prk.repository;

import com.bluemoon.prk.entity.Vehicle;
import com.bluemoon.prk.entity.VehicleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * EN: Database access for vehicles.
 * VI: Truy cập CSDL cho phương tiện.
 */
public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    // Combined optional filters, including normalized partial plate.
    @Query("""
            select v from Vehicle v
            where (:unitId is null or v.unitId = :unitId)
              and (:status is null or v.status = :status)
              and (:plate is null or upper(v.plateNumber) like concat('%', :plate, '%'))
            """)
    Page<Vehicle> search(@Param("unitId") Long unitId,
                         @Param("status") VehicleStatus status,
                         @Param("plate") String plate,
                         Pageable pageable);

    // EN: List vehicles belonging to an apartment, with pagination.
    // VI: Liệt kê phương tiện của một căn hộ, có phân trang.
    Page<Vehicle> findByUnitId(Long unitId, Pageable pageable);

    // EN: List vehicles by their current status.
    // VI: Liệt kê phương tiện theo trạng thái hiện tại.
    Page<Vehicle> findByStatus(VehicleStatus status, Pageable pageable);

    // EN: Filter by both apartment and current status.
    // VI: Lọc theo cả căn hộ và trạng thái hiện tại.
    Page<Vehicle> findByUnitIdAndStatus(
            Long unitId,
            VehicleStatus status,
            Pageable pageable
    );

    // EN: Search for part of a plate number, ignoring letter case.
    // VI: Tìm kiếm một phần biển số, không phân biệt chữ hoa/thường.
    Page<Vehicle> findByPlateNumberContainingIgnoreCase(
            String plateNumber,
            Pageable pageable
    );

    // EN: Check whether a plate already exists with a given status.
    // VI: Kiểm tra biển số đã tồn tại với trạng thái chỉ định hay chưa.
    boolean existsByPlateNumberIgnoreCaseAndStatus(
            String plateNumber,
            VehicleStatus status
    );

    // EN: Check duplicate plates while excluding the vehicle being updated.
    // VI: Kiểm tra trùng biển số, bỏ qua chính xe đang được cập nhật.
    boolean existsByPlateNumberIgnoreCaseAndStatusAndIdNot(
            String plateNumber,
            VehicleStatus status,
            Long excludedVehicleId
    );

    /**
     * EN: Lock a vehicle while processing registration/card changes.
     *     Must be called inside a service transaction.
     * VI: Khóa bản ghi xe khi xử lý thay đổi đăng ký/thẻ.
     *     Phải gọi trong transaction của service.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vehicle v where v.id = :id")
    Optional<Vehicle> findByIdForUpdate(@Param("id") Long id);
}