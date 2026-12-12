package com.bluemoon.hom.repository;

import com.bluemoon.hom.entity.ResidentHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ResidentHistoryRepository extends JpaRepository<ResidentHistory, Long> {

    List<ResidentHistory> findByResidentIdOrderByIdAsc(Long residentId);

    long countByEventType(String eventType);

    @Query("""
            select h from ResidentHistory h
            where (:residentId is null or h.residentId = :residentId)
              and (:householdId is null or h.householdId = :householdId)
              and (:fromDate is null or h.occurredOn >= :fromDate)
              and (:toDate is null or h.occurredOn <= :toDate)
              and (:eventType is null or upper(h.eventType) = :eventType)
            """)
    Page<ResidentHistory> search(@Param("residentId") Long residentId,
                                 @Param("householdId") Long householdId,
                                 @Param("fromDate") LocalDate fromDate,
                                 @Param("toDate") LocalDate toDate,
                                 @Param("eventType") String eventType,
                                 Pageable pageable);

    @Query("""
            select h from ResidentHistory h
            where h.occurredOn >= :fromDate and h.occurredOn <= :toDate
            order by h.occurredOn asc, h.id asc
            """)
    List<ResidentHistory> findAllInPeriod(@Param("fromDate") LocalDate fromDate,
                                          @Param("toDate") LocalDate toDate);
}
