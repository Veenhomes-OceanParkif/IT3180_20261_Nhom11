package com.bluemoon.aas.repository;

import com.bluemoon.common.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Repository chỉ đọc phục vụ tra cứu và xuất Nhật ký thao tác (UC-AAS-004, BR-AAS-006).
 * Không khai báo bất kỳ phương thức ghi/sửa/xóa nào để bảo toàn tính bất biến.
 */
public interface AuditLogQueryRepository extends Repository<AuditLog, Long> {

    Optional<AuditLog> findById(Long id);

    @Query("""
        SELECT a FROM AuditLog a
        WHERE (:fromTime IS NULL OR a.createdAt >= :fromTime)
          AND (:toTime IS NULL OR a.createdAt <= :toTime)
          AND (:actorLike IS NULL OR LOWER(a.actorUsername) LIKE :actorLike)
          AND (:actionLike IS NULL OR UPPER(a.actionType) LIKE :actionLike)
          AND (:targetType IS NULL OR UPPER(a.targetType) = :targetType)
          AND (:keywordLike IS NULL
               OR LOWER(a.actorUsername) LIKE :keywordLike
               OR LOWER(a.actionType) LIKE :keywordLike
               OR (a.targetType IS NOT NULL AND LOWER(a.targetType) LIKE :keywordLike)
               OR (a.targetId IS NOT NULL AND LOWER(a.targetId) LIKE :keywordLike)
               OR (a.details IS NOT NULL AND LOWER(a.details) LIKE :keywordLike))
        """)
    Page<AuditLog> search(
            @Param("fromTime") LocalDateTime fromTime,
            @Param("toTime") LocalDateTime toTime,
            @Param("actorLike") String actorLike,
            @Param("actionLike") String actionLike,
            @Param("targetType") String targetType,
            @Param("keywordLike") String keywordLike,
            Pageable pageable
    );
}
