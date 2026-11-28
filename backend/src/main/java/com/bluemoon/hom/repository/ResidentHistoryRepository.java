package com.bluemoon.hom.repository;

import com.bluemoon.hom.entity.ResidentHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ResidentHistoryRepository extends JpaRepository<ResidentHistory, Long> {

    List<ResidentHistory> findByResidentIdOrderByIdAsc(Long residentId);

    long countByEventType(String eventType);
}
