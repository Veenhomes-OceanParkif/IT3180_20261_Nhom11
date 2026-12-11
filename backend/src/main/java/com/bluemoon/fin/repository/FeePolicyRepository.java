package com.bluemoon.fin.repository;

import com.bluemoon.fin.entity.ApplicableUnitType;
import com.bluemoon.fin.entity.FeePolicy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface FeePolicyRepository extends JpaRepository<FeePolicy, Long> {

    List<FeePolicy> findByFeeTypeIdOrderByEffectiveFromDescIdDesc(Long feeTypeId);

    /**
     * Tìm chính sách xung đột hiệu lực cho cùng loại khoản thu và phạm vi loại Unit (BR-FIN-004).
     * Chính sách có unitType = NULL áp dụng toàn bộ loại Unit nên xung đột với cả chính sách cụ thể lẫn NULL.
     */
    @Query("""
        SELECT p FROM FeePolicy p
        WHERE p.feeTypeId = :feeTypeId
          AND (:excludeId IS NULL OR p.id <> :excludeId)
          AND (:unitType IS NULL OR p.unitType IS NULL OR p.unitType = :unitType)
          AND p.effectiveFrom <= :effectiveTo
          AND (p.effectiveTo IS NULL OR p.effectiveTo >= :effectiveFrom)
        ORDER BY p.effectiveFrom DESC, p.id DESC
        """)
    List<FeePolicy> findConflictingPolicies(
            @Param("feeTypeId") Long feeTypeId,
            @Param("unitType") ApplicableUnitType unitType,
            @Param("effectiveFrom") LocalDate effectiveFrom,
            @Param("effectiveTo") LocalDate effectiveTo,
            @Param("excludeId") Long excludeId
    );

    /**
     * Tra cứu phân trang danh sách chính sách tính phí (UC-FIN-002 LC2).
     */
    @Query("""
        SELECT p FROM FeePolicy p
        WHERE (:feeTypeId IS NULL OR p.feeTypeId = :feeTypeId)
          AND (:unitType IS NULL OR p.unitType = :unitType)
          AND (:effectiveOn IS NULL
               OR (p.effectiveFrom <= :effectiveOn AND (p.effectiveTo IS NULL OR p.effectiveTo >= :effectiveOn)))
        """)
    Page<FeePolicy> search(
            @Param("feeTypeId") Long feeTypeId,
            @Param("unitType") ApplicableUnitType unitType,
            @Param("effectiveOn") LocalDate effectiveOn,
            Pageable pageable
    );

    /**
     * Xác định chính sách đang hiệu lực tại ngày chốt kỳ cho một loại khoản thu và loại Unit (phục vụ UC-FIN-003, UC-FIN-004).
     */
    @Query("""
        SELECT p FROM FeePolicy p
        WHERE p.feeTypeId = :feeTypeId
          AND (p.unitType IS NULL OR p.unitType = :unitType)
          AND p.effectiveFrom <= :onDate
          AND (p.effectiveTo IS NULL OR p.effectiveTo >= :onDate)
        ORDER BY CASE WHEN p.unitType IS NOT NULL THEN 0 ELSE 1 END, p.effectiveFrom DESC
        """)
    List<FeePolicy> findEffectivePolicies(
            @Param("feeTypeId") Long feeTypeId,
            @Param("unitType") ApplicableUnitType unitType,
            @Param("onDate") LocalDate onDate
    );

    default Optional<FeePolicy> findEffectivePolicy(Long feeTypeId, ApplicableUnitType unitType, LocalDate onDate) {
        return findEffectivePolicies(feeTypeId, unitType, onDate).stream().findFirst();
    }

    /**
     * Kiểm tra có ít nhất một chính sách hiệu lực tại ngày chốt cho loại khoản thu (dù áp dụng chung hay theo loại Unit).
     */
    @Query("""
        SELECT COUNT(p) > 0 FROM FeePolicy p
        WHERE p.feeTypeId = :feeTypeId
          AND p.effectiveFrom <= :onDate
          AND (p.effectiveTo IS NULL OR p.effectiveTo >= :onDate)
        """)
    boolean existsEffectivePolicyOn(
            @Param("feeTypeId") Long feeTypeId,
            @Param("onDate") LocalDate onDate
    );
}
