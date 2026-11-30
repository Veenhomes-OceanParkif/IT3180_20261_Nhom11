package com.bluemoon.hrm.repository;

import com.bluemoon.hrm.entity.Employee;
import com.bluemoon.hrm.entity.EmploymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    boolean existsByEmployeeCode(String employeeCode);

    boolean existsByNationalIdHash(String nationalIdHash);

    boolean existsByDepartmentId(Long departmentId);

    boolean existsByJobPositionId(Long jobPositionId);

    /** keyword: đã viết thường dạng %...% (hoặc null); nationalIdHash: HMAC của CCCD (hoặc null). */
    @Query("""
            select e from Employee e
            where (:keyword is null or lower(e.fullName) like :keyword or lower(e.employeeCode) like :keyword)
              and (:nationalIdHash is null or e.nationalIdHash = :nationalIdHash)
              and (:status is null or e.status = :status)
            """)
    Page<Employee> search(@Param("keyword") String keyword,
                          @Param("nationalIdHash") String nationalIdHash,
                          @Param("status") EmploymentStatus status,
                          Pageable pageable);
}