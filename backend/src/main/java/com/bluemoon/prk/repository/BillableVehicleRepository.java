package com.bluemoon.prk.repository;

import com.bluemoon.prk.entity.PrkHistoryTarget;
import com.bluemoon.prk.entity.VehicleRegistration;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/** Read-only historical projection; no entity mutations or deletes exposed. */
public interface BillableVehicleRepository extends Repository<VehicleRegistration, Long> {

    interface BillableRow {
        Long getVehicleId();
        Long getUnitId();
        String getPlateNumber();
        String getVehicleTypeCode();
        Long getRegistrationId();
    }

    /*
     * Select latest status and detail entries as of cutoff, breaking equal-date
     * ties by the highest history ID. Do not filter by current entity status:
     * a registration cancelled after cutoff may have been approved at cutoff.
     */
    @Query("""
            select r.vehicleId as vehicleId, d.unitId as unitId,
                   d.plateNumber as plateNumber, d.vehicleTypeCode as vehicleTypeCode,
                   r.id as registrationId
            from VehicleRegistration r, VehicleDetailsHistory d,
                 PrkStatusHistory v, PrkStatusHistory s
            where r.effectiveFrom <= :cutoff
              and (r.effectiveTo is null or r.effectiveTo > :cutoff)
              and d.vehicleId = r.vehicleId
              and d.unitId = r.unitId
              and d.effectiveOn <= :cutoff
              and v.targetType = :vehicleTarget
              and v.targetId = r.vehicleId
              and v.vehicleId = r.vehicleId
              and v.effectiveOn <= :cutoff
              and v.newStatus = 'ACTIVE'
              and s.targetType = :registrationTarget
              and s.targetId = r.id
              and s.vehicleId = r.vehicleId
              and s.effectiveOn <= :cutoff
              and s.newStatus = 'APPROVED'
              and not exists (
                  select d2.id from VehicleDetailsHistory d2
                  where d2.vehicleId = d.vehicleId and d2.effectiveOn <= :cutoff
                    and (d2.effectiveOn > d.effectiveOn
                      or (d2.effectiveOn = d.effectiveOn and d2.id > d.id))
              )
              and not exists (
                  select v2.id from PrkStatusHistory v2
                  where v2.targetType = v.targetType and v2.targetId = v.targetId
                    and v2.effectiveOn <= :cutoff
                    and (v2.effectiveOn > v.effectiveOn
                      or (v2.effectiveOn = v.effectiveOn and v2.id > v.id))
              )
              and not exists (
                  select s2.id from PrkStatusHistory s2
                  where s2.targetType = s.targetType and s2.targetId = s.targetId
                    and s2.effectiveOn <= :cutoff
                    and (s2.effectiveOn > s.effectiveOn
                      or (s2.effectiveOn = s.effectiveOn and s2.id > s.id))
              )
            order by r.vehicleId, r.id
            """)
    List<BillableRow> findEligibleAtCutoff(
            @Param("cutoff") LocalDate cutoff,
            @Param("vehicleTarget") PrkHistoryTarget vehicleTarget,
            @Param("registrationTarget") PrkHistoryTarget registrationTarget
    );
}
