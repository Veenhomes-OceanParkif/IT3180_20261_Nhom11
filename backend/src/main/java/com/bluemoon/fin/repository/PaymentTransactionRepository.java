package com.bluemoon.fin.repository;

import com.bluemoon.fin.entity.PaymentStatus;
import com.bluemoon.fin.entity.PaymentTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    boolean existsByReferenceNoIgnoreCaseAndStatus(String referenceNo, PaymentStatus status);

    List<PaymentTransaction> findByHouseholdChargeIdOrderByPaidAtDescIdDesc(Long householdChargeId);

    @Query("""
            SELECT COALESCE(SUM(pt.amountApplied), 0) FROM PaymentTransaction pt
            WHERE pt.householdChargeId = :chargeId
              AND pt.status = :status
            """)
    BigDecimal sumAppliedByChargeIdAndStatus(@Param("chargeId") Long chargeId,
                                             @Param("status") PaymentStatus status);

    @Query("""
            SELECT COALESCE(SUM(pt.overpaidAmount), 0) FROM PaymentTransaction pt
            WHERE pt.householdChargeId = :chargeId
              AND pt.status = :status
            """)
    BigDecimal sumOverpaidByChargeIdAndStatus(@Param("chargeId") Long chargeId,
                                              @Param("status") PaymentStatus status);

    @Query("""
            SELECT pt FROM PaymentTransaction pt
            WHERE (:chargeId IS NULL OR pt.householdChargeId = :chargeId)
              AND (:status IS NULL OR pt.status = :status)
              AND (:keyword IS NULL
                   OR LOWER(pt.receiptCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(pt.payerName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(pt.referenceNo) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<PaymentTransaction> search(@Param("chargeId") Long chargeId,
                                    @Param("status") PaymentStatus status,
                                    @Param("keyword") String keyword,
                                    Pageable pageable);
}
