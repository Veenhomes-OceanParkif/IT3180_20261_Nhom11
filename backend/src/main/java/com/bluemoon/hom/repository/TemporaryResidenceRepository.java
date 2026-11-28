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
}
