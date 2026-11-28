package com.bluemoon.hom.repository;

import com.bluemoon.hom.entity.HouseholdMembership;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface HouseholdMembershipRepository extends JpaRepository<HouseholdMembership, Long> {

    List<HouseholdMembership> findByHouseholdIdAndLeftOnIsNull(Long householdId);

    List<HouseholdMembership> findByHouseholdIdOrderByJoinedOnAscIdAsc(Long householdId);

    Optional<HouseholdMembership> findByResidentIdAndLeftOnIsNull(Long residentId);

    Optional<HouseholdMembership> findByHouseholdIdAndResidentIdAndLeftOnIsNull(Long householdId, Long residentId);

    List<HouseholdMembership> findByResidentId(Long residentId);
}
