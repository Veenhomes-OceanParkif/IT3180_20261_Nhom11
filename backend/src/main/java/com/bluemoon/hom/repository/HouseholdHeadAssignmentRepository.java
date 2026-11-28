package com.bluemoon.hom.repository;

import com.bluemoon.hom.entity.HouseholdHeadAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface HouseholdHeadAssignmentRepository extends JpaRepository<HouseholdHeadAssignment, Long> {

    Optional<HouseholdHeadAssignment> findByHouseholdIdAndToDateIsNull(Long householdId);

    List<HouseholdHeadAssignment> findByHouseholdIdOrderByFromDateAscIdAsc(Long householdId);
}
