package com.bluemoon.hom.repository;

import com.bluemoon.hom.entity.PartyRole;
import com.bluemoon.hom.entity.UnitParty;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface UnitPartyRepository extends JpaRepository<UnitParty, Long> {

    List<UnitParty> findByUnitIdOrderByValidFromDescIdDesc(Long unitId);

    /** Bản ghi cùng Unit + cùng vai trò có hiệu lực chồng lấn [from, to] (to đã quy đổi null → 9999-12-31). */
    @Query("""
            select p from UnitParty p
            where p.unitId = :unitId and p.partyRole = :role
              and (:excludeId is null or p.id <> :excludeId)
              and p.validFrom <= :to
              and (p.validTo is null or p.validTo >= :from)
            """)
    List<UnitParty> findOverlaps(@Param("unitId") Long unitId,
                                 @Param("role") PartyRole role,
                                 @Param("from") LocalDate from,
                                 @Param("to") LocalDate to,
                                 @Param("excludeId") Long excludeId);
}
