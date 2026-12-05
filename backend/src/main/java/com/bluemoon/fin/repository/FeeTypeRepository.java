package com.bluemoon.fin.repository;

import com.bluemoon.fin.entity.FeeCategory;
import com.bluemoon.fin.entity.FeeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeeTypeRepository extends JpaRepository<FeeType, Long> {

    boolean existsByCode(String code);

    Optional<FeeType> findByCode(String code);

    @Query("""
        SELECT ft FROM FeeType ft
        WHERE (:includeInactive = true OR ft.active = true)
          AND (:category IS NULL OR ft.category = :category)
          AND (:keywordLike IS NULL
               OR LOWER(ft.code) LIKE :keywordLike
               OR LOWER(ft.name) LIKE :keywordLike)
        ORDER BY ft.code ASC
        """)
    List<FeeType> search(
            @Param("includeInactive") boolean includeInactive,
            @Param("category") FeeCategory category,
            @Param("keywordLike") String keywordLike
    );
}
