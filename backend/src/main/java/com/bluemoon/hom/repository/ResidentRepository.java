package com.bluemoon.hom.repository;

import com.bluemoon.hom.entity.Resident;
import com.bluemoon.hom.entity.ResidentLifecycleStatus;
import com.bluemoon.hom.entity.ResidenceType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ResidentRepository extends JpaRepository<Resident, Long> {

    Optional<Resident> findByNationalIdHash(String hash);

    /**
     * Tra cứu nhân khẩu. Các bộ lọc unitCode/floor/residenceType/relationship áp dụng trên
     * nơi cư trú hiện tại (membership chưa có left_on).
     */
    @Query("""
            select r from Resident r
            where (:name is null or lower(r.fullName) like :name)
              and (:hash is null or r.nationalIdHash = :hash)
              and (:status is null or r.lifecycleStatus = :status)
              and ((:unitCode is null and :floor is null and :resType is null and :rel is null)
                   or exists (select m.id from HouseholdMembership m, Household h, Unit u
                       where m.residentId = r.id and m.leftOn is null
                         and h.id = m.householdId and u.id = h.unitId
                         and (:unitCode is null or lower(u.unitCode) like :unitCode)
                         and (:floor is null or u.floorNumber = :floor)
                         and (:resType is null or m.residenceType = :resType)
                         and (:rel is null or lower(m.relationshipToHead) like :rel)))
            """)
    Page<Resident> search(@Param("name") String name,
                          @Param("hash") String hash,
                          @Param("status") ResidentLifecycleStatus status,
                          @Param("unitCode") String unitCode,
                          @Param("floor") Integer floor,
                          @Param("resType") ResidenceType residenceType,
                          @Param("rel") String relationship,
                          Pageable pageable);
}
