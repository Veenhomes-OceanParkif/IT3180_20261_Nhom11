package com.bluemoon.hom.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.hom.dto.ResidentHistoryResponse;
import com.bluemoon.hom.entity.Household;
import com.bluemoon.hom.entity.Resident;
import com.bluemoon.hom.entity.ResidentHistory;
import com.bluemoon.hom.repository.HouseholdRepository;
import com.bluemoon.hom.repository.ResidentHistoryRepository;
import com.bluemoon.hom.repository.ResidentRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Ghi nhận và tra cứu lịch sử biến động nhân khẩu vào bảng {@code resident_histories} (UC-HOM-008, BR-HOM-012).
 */
@Service
@RequiredArgsConstructor
public class ResidentHistoryService {

    private final ResidentHistoryRepository residentHistoryRepository;
    private final ResidentRepository residentRepository;
    private final HouseholdRepository householdRepository;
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

    @Transactional(readOnly = true)
    public Page<ResidentHistoryResponse> searchHistories(Long residentId,
                                                         Long householdId,
                                                         LocalDate fromDate,
                                                         LocalDate toDate,
                                                         String eventType,
                                                         Pageable pageable) {
        if (residentId == null && householdId == null) {
            throw BlueMoonException.badRequest("Phải chọn nhân khẩu (residentId) hoặc hộ gia đình (householdId) để xem lịch sử biến động");
        }
        if (residentId != null && !residentRepository.existsById(residentId)) {
            throw BlueMoonException.notFound("Không tìm thấy nhân khẩu với ID: " + residentId);
        }
        if (householdId != null && !householdRepository.existsById(householdId)) {
            throw BlueMoonException.notFound("Không tìm thấy hộ gia đình với ID: " + householdId);
        }
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw BlueMoonException.badRequest("Khoảng thời gian không hợp lệ: từ ngày không được sau đến ngày");
        }

        String normalizedEvent = (eventType == null || eventType.isBlank()) ? null : eventType.trim().toUpperCase();
        return residentHistoryRepository.search(residentId, householdId, fromDate, toDate, normalizedEvent, pageable)
                .map(this::toResponse);
    }

    private ResidentHistoryResponse toResponse(ResidentHistory h) {
        String residentName = residentRepository.findById(h.getResidentId())
                .map(Resident::getFullName)
                .orElse(null);
        String householdCode = h.getHouseholdId() != null
                ? householdRepository.findById(h.getHouseholdId()).map(Household::getHouseholdCode).orElse(null)
                : null;
        return ResidentHistoryResponse.builder()
                .id(h.getId())
                .residentId(h.getResidentId())
                .residentName(residentName)
                .householdId(h.getHouseholdId())
                .householdCode(householdCode)
                .eventType(h.getEventType())
                .oldValue(h.getOldValue())
                .newValue(h.getNewValue())
                .occurredOn(h.getOccurredOn())
                .recordedBy(h.getRecordedBy())
                .createdAt(h.getCreatedAt())
                .build();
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
