package com.bluemoon.fin.repository;

import com.bluemoon.fin.entity.ChargeStatus;
import com.bluemoon.fin.entity.HouseholdCharge;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface HouseholdChargeRepository extends JpaRepository<HouseholdCharge, Long> {

    boolean existsByCollectionPeriodIdAndHouseholdIdAndFeeTypeIdAndStatusNot(
            Long collectionPeriodId, Long householdId, Long feeTypeId, ChargeStatus excludedStatus);

    boolean existsByUnitIdAndStatusNot(Long unitId, ChargeStatus excludedStatus);

    List<HouseholdCharge> findByCollectionPeriodIdAndStatusNot(Long collectionPeriodId, ChargeStatus excludedStatus);

    List<HouseholdCharge> findByHouseholdIdAndStatusNotOrderByIdDesc(Long householdId, ChargeStatus excludedStatus);

    List<HouseholdCharge> findByUnitIdAndStatusNotOrderByIdDesc(Long unitId, ChargeStatus excludedStatus);

    @Query("""
            SELECT COUNT(hc) > 0 FROM HouseholdCharge hc
            WHERE hc.householdId = :householdId
              AND hc.status IN ('UNPAID', 'PARTIAL')
              AND hc.amountDue > hc.amountPaid
            """)
    boolean hasOutstandingDebtByHouseholdId(@Param("householdId") Long householdId);

    @Query("""
            SELECT hc FROM HouseholdCharge hc
            JOIN CollectionPeriod cp ON cp.id = hc.collectionPeriodId
            WHERE (:collectionPeriodId IS NULL OR hc.collectionPeriodId = :collectionPeriodId)
              AND (:feeTypeId IS NULL OR hc.feeTypeId = :feeTypeId)
              AND (:householdId IS NULL OR hc.householdId = :householdId)
              AND (:unitId IS NULL OR hc.unitId = :unitId)
              AND (:status IS NULL OR hc.status = :status)
              AND (:fromDate IS NULL OR cp.startDate >= :fromDate)
              AND (:toDate IS NULL OR cp.startDate <= :toDate)
              AND (:keyword IS NULL
                   OR LOWER(hc.unitCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(hc.householdCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(cp.code) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<HouseholdCharge> search(@Param("collectionPeriodId") Long collectionPeriodId,
                                 @Param("feeTypeId") Long feeTypeId,
                                 @Param("householdId") Long householdId,
                                 @Param("unitId") Long unitId,
                                 @Param("status") ChargeStatus status,
                                 @Param("fromDate") LocalDate fromDate,
                                 @Param("toDate") LocalDate toDate,
                                 @Param("keyword") String keyword,
                                 Pageable pageable);
}
