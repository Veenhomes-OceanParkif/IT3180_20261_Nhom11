package com.bluemoon.hom.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.crypto.NationalIdCrypto;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.FinanceDebtCheckProvider;
import com.bluemoon.hom.dto.UnitCreateRequest;
import com.bluemoon.hom.dto.UnitPartyResponse;
import com.bluemoon.hom.dto.UnitResponse;
import com.bluemoon.hom.dto.UnitUpdateRequest;
import com.bluemoon.hom.entity.*;
import com.bluemoon.hom.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Nghiệp vụ quản lý Căn hộ / Unit (UC-HOM-001, UC-HOM-007).
 */
@Service
@RequiredArgsConstructor
public class UnitService {

    private final UnitRepository unitRepository;
    private final HouseholdRepository householdRepository;
    private final HouseholdHeadAssignmentRepository headAssignmentRepository;
    private final ResidentRepository residentRepository;
    private final UnitPartyRepository unitPartyRepository;
    private final NationalIdCrypto nationalIdCrypto;
    private final FinanceDebtCheckProvider financeDebtCheckProvider;
    private final AuditLogger auditLogger;

    @Value("${app.hom.unit-code-regex:^[A-Z]\\d{3,4}$}")
    private String unitCodeRegex;

    @Transactional
    public UnitResponse createUnit(UnitCreateRequest req,
                                   Long actorId, String actorUsername, String actorRole, String clientIp) {
        String code = req.getUnitCode().trim().toUpperCase();
        if (!Pattern.matches(unitCodeRegex, code)) {
            throw BlueMoonException.badRequest("Mã căn hộ '" + code + "' không đúng định dạng cấu hình (ví dụ: A1205)");
        }
        if (unitRepository.existsByUnitCode(code)) {
            throw BlueMoonException.conflict("Mã căn hộ '" + code + "' đã tồn tại");
        }

        Unit unit = new Unit();
        unit.setUnitCode(code);
        unit.setUnitType(req.getUnitType());
        unit.setFloorNumber(req.getFloorNumber());
        unit.setAreaM2(req.getAreaM2());
        unit.setActive(true);
        Unit saved = unitRepository.save(unit);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.UNIT_CREATED)
                .targetType(AuditTargetType.UNIT)
                .targetId(String.valueOf(saved.getId()))
                .details("Tạo căn hộ " + saved.getUnitCode() + ", tầng " + saved.getFloorNumber() + ", diện tích " + saved.getAreaM2() + " m2")
                .clientIp(clientIp)
                .build());

        return toSummaryResponse(saved, null);
    }

    @Transactional
    public UnitResponse updateUnit(Long id, UnitUpdateRequest req,
                                   Long actorId, String actorUsername, String actorRole, String clientIp) {
        Unit unit = unitRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy căn hộ với ID: " + id));
        if (!unit.isActive()) {
            throw BlueMoonException.badRequest("Căn hộ đã ngừng sử dụng, không thể cập nhật");
        }

        boolean areaChanged = unit.getAreaM2().compareTo(req.getAreaM2()) != 0;
        boolean hadHouseholdOrCharges = householdRepository.existsByUnitId(id)
                || financeDebtCheckProvider.hasUnitCharges(id);

        unit.setUnitType(req.getUnitType());
        unit.setFloorNumber(req.getFloorNumber());
        unit.setAreaM2(req.getAreaM2());
        Unit saved = unitRepository.save(unit);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.UNIT_UPDATED)
                .targetType(AuditTargetType.UNIT)
                .targetId(String.valueOf(saved.getId()))
                .details("Cập nhật căn hộ " + saved.getUnitCode() + ": tầng " + saved.getFloorNumber() + ", diện tích " + saved.getAreaM2() + " m2")
                .clientIp(clientIp)
                .build());

        String warning = (areaChanged && hadHouseholdOrCharges)
                ? "Lưu ý: Thay đổi diện tích chỉ áp dụng cho các kỳ thu phát sinh sau, khoản thu cũ giữ nguyên snapshot."
                : null;
        return toSummaryResponse(saved, warning);
    }

    @Transactional
    public UnitResponse deactivateUnit(Long id,
                                       Long actorId, String actorUsername, String actorRole, String clientIp) {
        Unit unit = unitRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy căn hộ với ID: " + id));
        if (!unit.isActive()) {
            throw BlueMoonException.badRequest("Căn hộ đã ở trạng thái ngừng sử dụng");
        }
        if (householdRepository.existsByUnitId(id)) {
            throw BlueMoonException.conflict("Căn hộ đã phát sinh hộ gia đình, không thể xóa mềm/ngừng sử dụng");
        }
        if (financeDebtCheckProvider.hasUnitCharges(id)) {
            throw BlueMoonException.conflict("Căn hộ đã phát sinh nghĩa vụ thu (charge), không thể xóa mềm/ngừng sử dụng");
        }

        unit.setActive(false);
        Unit saved = unitRepository.save(unit);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.UNIT_DEACTIVATED)
                .targetType(AuditTargetType.UNIT)
                .targetId(String.valueOf(saved.getId()))
                .details("Ngừng sử dụng căn hộ " + saved.getUnitCode())
                .clientIp(clientIp)
                .build());

        return toSummaryResponse(saved, null);
    }

    @Transactional(readOnly = true)
    public Page<UnitResponse> searchUnits(boolean includeInactive,
                                          UnitType unitType,
                                          Integer floorNumber,
                                          BigDecimal minArea,
                                          BigDecimal maxArea,
                                          Boolean occupied,
                                          String keyword,
                                          Pageable pageable) {
        if (minArea != null && maxArea != null && minArea.compareTo(maxArea) > 0) {
            throw BlueMoonException.badRequest("Diện tích tối thiểu không được lớn hơn diện tích tối đa");
        }
        String kw = normalizeLike(keyword);
        return unitRepository.search(includeInactive, unitType, floorNumber, minArea, maxArea, kw, occupied, pageable)
                .map(u -> toSummaryResponse(u, null));
    }

    @Transactional(readOnly = true)
    public UnitResponse getUnitDetail(Long id, String actorRole) {
        Unit unit = unitRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy căn hộ với ID: " + id));

        UnitResponse summary = toSummaryResponse(unit, null);
        LocalDate today = LocalDate.now();
        List<UnitPartyResponse> activeParties = unitPartyRepository.findByUnitIdOrderByValidFromDescIdDesc(id)
                .stream()
                .filter(p -> !p.getValidFrom().isAfter(today) && (p.getValidTo() == null || !p.getValidTo().isBefore(today)))
                .map(p -> toPartyResponse(p, actorRole))
                .toList();

        return UnitResponse.builder()
                .id(summary.getId())
                .unitCode(summary.getUnitCode())
                .unitType(summary.getUnitType())
                .floorNumber(summary.getFloorNumber())
                .areaM2(summary.getAreaM2())
                .active(summary.isActive())
                .occupied(summary.isOccupied())
                .occupancyStatus(summary.getOccupancyStatus())
                .currentHouseholdId(summary.getCurrentHouseholdId())
                .currentHouseholdCode(summary.getCurrentHouseholdCode())
                .currentHeadName(summary.getCurrentHeadName())
                .createdAt(summary.getCreatedAt())
                .updatedAt(summary.getUpdatedAt())
                .activeParties(activeParties)
                .build();
    }

    @Transactional
    public byte[] exportUnitsExcel(boolean includeInactive,
                                   UnitType unitType,
                                   Integer floorNumber,
                                   BigDecimal minArea,
                                   BigDecimal maxArea,
                                   Boolean occupied,
                                   String keyword,
                                   Long actorId, String actorUsername, String actorRole, String clientIp) {
        List<UnitResponse> items = searchUnits(includeInactive, unitType, floorNumber, minArea, maxArea,
                occupied, keyword, Pageable.unpaged()).getContent();

        List<String> headers = List.of("STT", "Mã căn hộ", "Tầng", "Loại", "Diện tích (m²)", "Trạng thái", "Chủ hộ hiện tại");
        List<List<String>> rows = new ArrayList<>();
        int stt = 1;
        for (UnitResponse u : items) {
            rows.add(List.of(
                    String.valueOf(stt++),
                    u.getUnitCode(),
                    String.valueOf(u.getFloorNumber()),
                    u.getUnitType().name(),
                    u.getAreaM2().toPlainString(),
                    u.getOccupancyStatus(),
                    u.getCurrentHeadName() != null ? u.getCurrentHeadName() : ""
            ));
        }

        byte[] xlsx = SimpleXlsxExporter.exportSheet("Danh sach can ho", headers, rows);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.HOM_EXPORTED)
                .targetType(AuditTargetType.UNIT)
                .details("Xuất danh sách " + items.size() + " căn hộ ra Excel")
                .clientIp(clientIp)
                .build());

        return xlsx;
    }

    UnitResponse toSummaryResponse(Unit unit, String warning) {
        Optional<Household> activeHh = householdRepository.findByUnitIdAndStatus(unit.getId(), HouseholdStatus.ACTIVE);
        boolean occupied = activeHh.isPresent();
        String headName = null;
        if (occupied) {
            headName = headAssignmentRepository.findByHouseholdIdAndToDateIsNull(activeHh.get().getId())
                    .flatMap(a -> residentRepository.findById(a.getResidentId()))
                    .map(Resident::getFullName)
                    .orElse(null);
        }
        return UnitResponse.builder()
                .id(unit.getId())
                .unitCode(unit.getUnitCode())
                .unitType(unit.getUnitType())
                .floorNumber(unit.getFloorNumber())
                .areaM2(unit.getAreaM2())
                .active(unit.isActive())
                .occupied(occupied)
                .occupancyStatus(occupied ? "Đang ở" : "Trống")
                .currentHouseholdId(activeHh.map(Household::getId).orElse(null))
                .currentHouseholdCode(activeHh.map(Household::getHouseholdCode).orElse(null))
                .currentHeadName(headName)
                .createdAt(unit.getCreatedAt())
                .updatedAt(unit.getUpdatedAt())
                .warning(warning)
                .build();
    }

    UnitPartyResponse toPartyResponse(UnitParty p, String actorRole) {
        LocalDate today = LocalDate.now();
        boolean active = !p.getValidFrom().isAfter(today) && (p.getValidTo() == null || !p.getValidTo().isBefore(today));
        String nid = null;
        if (p.getNationalIdEnc() != null || p.getNationalIdLast4() != null) {
            nid = "ACCOUNTANT".equals(actorRole)
                    ? NationalIdCrypto.mask(p.getNationalIdLast4())
                    : (p.getNationalIdEnc() != null ? nationalIdCrypto.decrypt(p.getNationalIdEnc()) : NationalIdCrypto.mask(p.getNationalIdLast4()));
        }
        return UnitPartyResponse.builder()
                .id(p.getId())
                .unitId(p.getUnitId())
                .partyRole(p.getPartyRole())
                .fullName(p.getFullName())
                .nationalId(nid)
                .phone(p.getPhone())
                .email(p.getEmail())
                .validFrom(p.getValidFrom())
                .validTo(p.getValidTo())
                .active(active)
                .build();
    }

    private String normalizeLike(String kw) {
        if (kw == null || kw.isBlank()) return null;
        return "%" + kw.trim().toLowerCase() + "%";
    }
}
