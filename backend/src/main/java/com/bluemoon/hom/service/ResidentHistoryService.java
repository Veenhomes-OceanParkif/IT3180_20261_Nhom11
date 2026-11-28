package com.bluemoon.hom.service;

import com.bluemoon.hom.entity.ResidentHistory;
import com.bluemoon.hom.repository.ResidentHistoryRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * Ghi nhận lịch sử biến động nhân khẩu vào bảng {@code resident_histories} (BR-HOM-012).
 * Dữ liệu được ghi từ Sprint 1 để phục vụ UC-HOM-008 ở Sprint 2.
 */
@Service
@RequiredArgsConstructor
public class ResidentHistoryService {

    private final ResidentHistoryRepository residentHistoryRepository;
    private final ObjectMapper objectMapper;

    public void record(Long residentId,
                       Long householdId,
                       String eventType,
                       Object oldValue,
                       Object newValue,
                       LocalDate occurredOn,
                       String recordedBy) {
        ResidentHistory history = new ResidentHistory();
        history.setResidentId(residentId);
        history.setHouseholdId(householdId);
        history.setEventType(eventType);
        history.setOldValue(toJson(oldValue));
        history.setNewValue(toJson(newValue));
        history.setOccurredOn(occurredOn != null ? occurredOn : LocalDate.now());
        history.setRecordedBy(recordedBy);
        residentHistoryRepository.save(history);
    }

    private String toJson(Object value) {
        if (value == null) return null;
        if (value instanceof String s) return s;
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return String.valueOf(value);
        }
    }
}
