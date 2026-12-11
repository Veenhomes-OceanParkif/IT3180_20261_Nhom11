package com.bluemoon.fin.repository;

import com.bluemoon.fin.entity.CollectionPeriod;
import com.bluemoon.fin.entity.CollectionPeriodStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface CollectionPeriodRepository extends JpaRepository<CollectionPeriod, Long> {

    boolean existsByCodeIgnoreCase(String code);

    Optional<CollectionPeriod> findByCodeIgnoreCase(String code);

    boolean existsByFeeTypeIdAndStatus(Long feeTypeId, CollectionPeriodStatus status);

    /**
     * Kiểm tra trùng khoảng thời gian [startDate, endDate] với kỳ khác cùng loại khoản thu (UC-FIN-003 3.2).
     */
    @Query("""
            SELECT COUNT(cp) > 0 FROM CollectionPeriod cp
            WHERE cp.feeTypeId = :feeTypeId
              AND cp.startDate <= :endDate
              AND cp.endDate >= :startDate
            """)
    boolean existsOverlappingPeriod(@Param("feeTypeId") Long feeTypeId,
                                    @Param("startDate") LocalDate startDate,
                                    @Param("endDate") LocalDate endDate);

    @Query("""
            SELECT cp FROM CollectionPeriod cp
            WHERE (:feeTypeId IS NULL OR cp.feeTypeId = :feeTypeId)
              AND (:status IS NULL OR cp.status = :status)
              AND (:keyword IS NULL OR LOWER(cp.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(cp.name) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<CollectionPeriod> search(@Param("feeTypeId") Long feeTypeId,
                                  @Param("status") CollectionPeriodStatus status,
                                  @Param("keyword") String keyword,
                                  Pageable pageable);
}
