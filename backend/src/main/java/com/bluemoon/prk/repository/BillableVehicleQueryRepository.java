package com.bluemoon.prk.repository;

import com.bluemoon.prk.entity.RegistrationStatus;
import com.bluemoon.prk.entity.Vehicle;
import com.bluemoon.prk.entity.VehicleStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/** Truy vấn chỉ đọc cho UC-PRK-004: mỗi dòng là {Vehicle, VehicleRegistration}. */
public interface BillableVehicleQueryRepository extends Repository<Vehicle, Long> {

    @Query("select v, r from Vehicle v, VehicleRegistration r "
            + "where r.vehicleId = v.id and v.status = :vehicleStatus and r.status = :regStatus "
            + "and (r.effectiveFrom is null or r.effectiveFrom <= :cutoff) "
            + "and (r.effectiveTo is null or r.effectiveTo >= :cutoff) "
            + "order by v.unitId, v.plateNumber, r.id")
    List<Object[]> findEligible(@Param("vehicleStatus") VehicleStatus vehicleStatus,
                                @Param("regStatus") RegistrationStatus regStatus,
                                @Param("cutoff") LocalDate cutoff);

    @Query("select v, r from Vehicle v, VehicleRegistration r "
            + "where r.vehicleId = v.id and v.unitId = :unitId and v.status = :vehicleStatus and r.status = :regStatus "
            + "and (r.effectiveFrom is null or r.effectiveFrom <= :cutoff) "
            + "and (r.effectiveTo is null or r.effectiveTo >= :cutoff) "
            + "order by v.plateNumber, r.id")
    List<Object[]> findEligibleOfUnit(@Param("unitId") Long unitId,
                                      @Param("vehicleStatus") VehicleStatus vehicleStatus,
                                      @Param("regStatus") RegistrationStatus regStatus,
                                      @Param("cutoff") LocalDate cutoff);
}
