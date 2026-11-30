package com.bluemoon.hrm.repository;

import com.bluemoon.hrm.entity.JobPosition;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobPositionRepository extends JpaRepository<JobPosition, Long> {

    boolean existsByCode(String code);
}