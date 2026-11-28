package com.bluemoon.hom.repository;

import com.bluemoon.hom.entity.Unit;
import com.bluemoon.hom.entity.UnitType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface UnitRepository extends JpaRepository<Unit, Long> {

    boolean existsByUnitCode(String unitCode);

    Optional<Unit> findByUnitCode(String unitCode);

    /** Khóa bi quan để chặn race condition khi tạo hộ cho cùng một Unit (BR-HOM-003). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Unit u where u.id = :id")
    Optional<Unit> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select u from Unit u
            where (:includeInactive = true or u.active = true)
              and (:type is null or u.unitType = :type)
              and (:floor is null or u.floorNumber = :floor)
              and (:minArea is null or u.areaM2 >= :minArea)
              and (:maxArea is null or u.areaM2 <= :maxArea)
              and (:kw is null or lower(u.unitCode) like :kw)
              and (:occupied is null
                   or (:occupied = true and exists (select h.id from Household h
                          where h.unitId = u.id and h.status = com.bluemoon.hom.entity.HouseholdStatus.ACTIVE))
                   or (:occupied = false and not exists (select h2.id from Household h2
                          where h2.unitId = u.id and h2.status = com.bluemoon.hom.entity.HouseholdStatus.ACTIVE)))
            """)
    Page<Unit> search(@Param("includeInactive") boolean includeInactive,
                      @Param("type") UnitType type,
                      @Param("floor") Integer floor,
                      @Param("minArea") BigDecimal minArea,
                      @Param("maxArea") BigDecimal maxArea,
                      @Param("kw") String keyword,
                      @Param("occupied") Boolean occupied,
                      Pageable pageable);

    @Query("select u from Unit u where u.active = true order by u.unitCode")
    List<Unit> findAllActiveOrdered();
}
