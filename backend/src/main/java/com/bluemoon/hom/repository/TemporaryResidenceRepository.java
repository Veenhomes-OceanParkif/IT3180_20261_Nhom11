package com.bluemoon.hom.repository;

import com.bluemoon.hom.entity.TemporaryResidence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface TemporaryResidenceRepository extends JpaRepository<TemporaryResidence, Long> {

    List<TemporaryResidence> findByMembershipIdOrderByStartDateDesc(Long membershipId);

    @Query("""
            select t from TemporaryResidence t
            where t.membershipId in :ids and t.startDate <= :end and t.endDate >= :start
              and (:excludeId is null or t.id <> :excludeId)
            """)
    List<TemporaryResidence> findOverlaps(@Param("ids") Collection<Long> membershipIds,
                                          @Param("start") LocalDate start,
                                          @Param("end") LocalDate end,
                                          @Param("excludeId") Long excludeId);

    /** Lấy bản ghi tạm trú hiện hành của các thành viên đang TEMPORARY_RESIDENCE sắp hết hạn / quá hạn (UC-HOM-009). */
    @Query("""
            select t from TemporaryResidence t, HouseholdMembership m, Household h, Resident r
            where t.membershipId = m.id
              and m.leftOn is null
              and m.residenceType = com.bluemoon.hom.entity.ResidenceType.TEMPORARY_RESIDENCE
              and h.id = m.householdId and h.status = com.bluemoon.hom.entity.HouseholdStatus.ACTIVE
              and r.id = m.residentId and r.lifecycleStatus = com.bluemoon.hom.entity.ResidentLifecycleStatus.ACTIVE
              and t.id = (select max(t2.id) from TemporaryResidence t2 where t2.membershipId = m.id)
              and t.endDate <= :thresholdDate
            """)
    List<TemporaryResidence> findExpiringOrOverdue(@Param("thresholdDate") LocalDate thresholdDate);
}
