package com.bluemoon.prk.repository;

import com.bluemoon.prk.entity.ParkingCardStatus;
import com.bluemoon.prk.entity.RegistrationStatus;
import com.bluemoon.prk.entity.Vehicle;
import com.bluemoon.prk.entity.VehicleStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/** Read-only current parking projection for UC-REP-002. No write operations. */
public interface ParkingSummaryRepository extends Repository<Vehicle, Long> {

    interface SummaryRow {
        Long getVehicleId();
        String getPlateNumber();
        String getVehicleTypeCode();
        String getBrand();
        String getColor();
        RegistrationStatus getRegistrationStatus();
        String getCardNumber();
    }

    // One query, no N+1 lookups or write locks. A card is optional, but only
    // an ISSUED card belonging to the current registration may be displayed.
    @Query("""
            select v.id as vehicleId, v.plateNumber as plateNumber,
                   v.vehicleTypeCode as vehicleTypeCode, v.brand as brand,
                   v.color as color, r.status as registrationStatus,
                   c.cardNumber as cardNumber
            from Vehicle v
            join VehicleRegistration r on r.vehicleId = v.id and r.unitId = v.unitId
            left join ParkingCard c on c.vehicleId = v.id
                and c.registrationId = r.id and c.status = :issued
            where v.unitId = :unitId and v.status = :active
              and r.status = :approved and r.effectiveFrom <= :today
              and (r.effectiveTo is null or r.effectiveTo > :today)
            order by v.id
            """)
    List<SummaryRow> findCurrentVehicles(
            @Param("unitId") Long unitId,
            @Param("today") LocalDate today,
            @Param("active") VehicleStatus active,
            @Param("approved") RegistrationStatus approved,
            @Param("issued") ParkingCardStatus issued);
}
