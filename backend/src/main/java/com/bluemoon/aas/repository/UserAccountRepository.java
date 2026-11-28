package com.bluemoon.aas.repository;

import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository cho UserAccount
 * UC-AAS-001, UC-AAS-002, UC-AAS-003
 */
@Repository
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmployeeId(Long employeeId);

    boolean existsByEmployeeIdAndIdNot(Long employeeId, Long excludeId);

    /** Đếm số tài khoản ADMIN đang ACTIVE (BR-AAS-007) */
    long countByRoleAndStatus(UserRole role, UserStatus status);

    /** Tìm kiếm phân trang theo keyword (username/fullName) và lọc theo role, status */
    @Query("""
        SELECT u FROM UserAccount u
        WHERE (:keyword IS NULL OR :keyword = ''
               OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')))
          AND (:role IS NULL OR u.role = :role)
          AND (:status IS NULL OR u.status = :status)
        """)
    Page<UserAccount> findByFilters(
            @Param("keyword") String keyword,
            @Param("role") UserRole role,
            @Param("status") UserStatus status,
            Pageable pageable
    );
}
