package com.bluemoon.hom.repository;

import com.bluemoon.hom.entity.TemporaryAbsence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface TemporaryAbsenceRepository extends JpaRepository<TemporaryAbsence, Long> {

    List<TemporaryAbsence> findByMembershipIdOrderByStartDateDesc(Long membershipId);

    /** Thời điểm kết thúc hiệu lực = ngày về thực tế nếu có, ngược lại ngày về dự kiến. */
    @Query("""
            select t from TemporaryAbsence t
            where t.membershipId in :ids and t.startDate <= :end
              and coalesce(t.actualEndDate, t.expectedEndDate) >= :start
              and (:excludeId is null or t.id <> :excludeId)
            """)
    List<TemporaryAbsence> findOverlaps(@Param("ids") Collection<Long> membershipIds,
                                        @Param("start") LocalDate start,
                                        @Param("end") LocalDate end,
                                        @Param("excludeId") Long excludeId);
}
