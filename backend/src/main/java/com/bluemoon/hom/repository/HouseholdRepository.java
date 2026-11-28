package com.bluemoon.hom.repository;

import com.bluemoon.hom.entity.Household;
import com.bluemoon.hom.entity.HouseholdStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface HouseholdRepository extends JpaRepository<Household, Long> {

    boolean existsByHouseholdCode(String householdCode);

    boolean existsByUnitId(Long unitId);

    Optional<Household> findByUnitIdAndStatus(Long unitId, HouseholdStatus status);

    List<Household> findByStatus(HouseholdStatus status);

    @Query("""
            select h from Household h
            where h.unitId = :unitId and h.startedOn <= :asOf
              and (h.endedOn is null or h.endedOn >= :asOf)
            order by h.startedOn desc
            """)
    List<Household> findOfUnitAsOf(@Param("unitId") Long unitId, @Param("asOf") LocalDate asOf);

    @Query("""
            select h from Household h
            where (:status is null or h.status = :status)
              and (:unitCode is null or exists (select u.id from Unit u
                     where u.id = h.unitId and lower(u.unitCode) like :unitCode))
              and (:kw is null or lower(h.householdCode) like :kw
                   or exists (select a.id from HouseholdHeadAssignment a, Resident r
                     where a.householdId = h.id and a.toDate is null and r.id = a.residentId
                       and lower(r.fullName) like :kw))
            """)
    Page<Household> search(@Param("status") HouseholdStatus status,
                           @Param("unitCode") String unitCode,
                           @Param("kw") String keyword,
                           Pageable pageable);
}
