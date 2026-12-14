package com.bluemoon.prk.repository;

import com.bluemoon.prk.entity.RegistrationStatus;
import com.bluemoon.prk.entity.VehicleRegistration;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

/**
 * EN: Database access for vehicle registrations.
 * VI: Truy cập CSDL cho đăng ký phương tiện.
 */
public interface VehicleRegistrationRepository
        extends JpaRepository<VehicleRegistration, Long> {

    /** Optional combined filters for the registration work queue. */
    @Query("""
            select r from VehicleRegistration r
            where (:vehicleId is null or r.vehicleId = :vehicleId)
              and (:unitId is null or r.unitId = :unitId)
              and (:status is null or r.status = :status)
            """)
    Page<VehicleRegistration> search(@Param("vehicleId") Long vehicleId,
                                     @Param("unitId") Long unitId,
                                     @Param("status") RegistrationStatus status,
                                     Pageable pageable);

    // EN: List a vehicle's registrations, newest first.
    // VI: Liệt kê đăng ký của xe, bản ghi mới nhất trước.
    Page<VehicleRegistration> findByVehicleIdOrderByCreatedAtDescIdDesc(
            Long vehicleId,
            Pageable pageable
    );

    // EN: List registrations by processing status, such as PENDING.
    // VI: Liệt kê đăng ký theo trạng thái xử lý, ví dụ PENDING.
    Page<VehicleRegistration> findByStatus(
            RegistrationStatus status,
            Pageable pageable
    );

    // EN: List registrations associated with an apartment snapshot.
    // VI: Liệt kê đăng ký theo căn hộ được lưu tại thời điểm tiếp nhận.
    Page<VehicleRegistration> findByUnitId(
            Long unitId,
            Pageable pageable
    );

    // EN: Check whether a vehicle has a registration with a given status.
    // VI: Kiểm tra xe có đăng ký mang trạng thái chỉ định hay không.
    boolean existsByVehicleIdAndStatus(
            Long vehicleId,
            RegistrationStatus status
    );

    // EN: Check several statuses, for example PENDING or APPROVED.
    // VI: Kiểm tra nhiều trạng thái, ví dụ PENDING hoặc APPROVED.
    boolean existsByVehicleIdAndStatusIn(
            Long vehicleId,
            Collection<RegistrationStatus> statuses
    );

    /**
     * EN: Lock the registration before approving, rejecting or cancelling.
     *     The service must recheck its status after acquiring the lock.
     * VI: Khóa đăng ký trước khi duyệt, từ chối hoặc hủy.
     *     Service phải kiểm tra lại trạng thái sau khi lấy khóa.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from VehicleRegistration r where r.id = :id")
    Optional<VehicleRegistration> findByIdForUpdate(@Param("id") Long id);
}