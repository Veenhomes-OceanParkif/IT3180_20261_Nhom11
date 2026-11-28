package com.bluemoon.hom.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.crypto.NationalIdCrypto;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.hom.dto.EndUnitPartyRequest;
import com.bluemoon.hom.dto.UnitPartyRequest;
import com.bluemoon.hom.dto.UnitPartyResponse;
import com.bluemoon.hom.entity.PartyRole;
import com.bluemoon.hom.entity.Unit;
import com.bluemoon.hom.entity.UnitParty;
import com.bluemoon.hom.repository.UnitPartyRepository;
import com.bluemoon.hom.repository.UnitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Nghiệp vụ quản lý chủ sở hữu và người đại diện thuê (UC-HOM-002, BR-HOM-006).
 */
@Service
@RequiredArgsConstructor
public class UnitPartyService {

    private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

    private final UnitPartyRepository unitPartyRepository;
    private final UnitRepository unitRepository;
    private final NationalIdCrypto nationalIdCrypto;
    private final UnitService unitService;
    private final AuditLogger auditLogger;

    @Transactional(readOnly = true)
    public List<UnitPartyResponse> listParties(Long unitId, String actorRole) {
        if (!unitRepository.existsById(unitId)) {
            throw BlueMoonException.notFound("Không tìm thấy căn hộ với ID: " + unitId);
        }
        return unitPartyRepository.findByUnitIdOrderByValidFromDescIdDesc(unitId)
                .stream()
                .map(p -> unitService.toPartyResponse(p, actorRole))
                .toList();
    }

    @Transactional
    public UnitPartyResponse addParty(Long unitId, UnitPartyRequest req,
                                      Long actorId, String actorUsername, String actorRole, String clientIp) {
        Unit unit = unitRepository.findById(unitId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy căn hộ với ID: " + unitId));
        if (!unit.isActive()) {
            throw BlueMoonException.badRequest("Căn hộ đã ngừng sử dụng");
        }

        validateRangeAndOverlap(unitId, req.getPartyRole(), req.getValidFrom(), req.getValidTo(), null);

        UnitParty party = new UnitParty();
        party.setUnitId(unitId);
        applyFields(party, req);
        UnitParty saved = unitPartyRepository.save(party);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.UNIT_PARTY_CREATED)
                .targetType(AuditTargetType.UNIT_PARTY)
                .targetId(String.valueOf(saved.getId()))
                .details("Ghi nhận " + saved.getPartyRole() + " '" + saved.getFullName() + "' cho căn hộ " + unit.getUnitCode())
                .clientIp(clientIp)
                .build());

        return unitService.toPartyResponse(saved, actorRole);
    }

    @Transactional
    public UnitPartyResponse updateParty(Long partyId, UnitPartyRequest req,
                                         Long actorId, String actorUsername, String actorRole, String clientIp) {
        UnitParty party = unitPartyRepository.findById(partyId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy bản ghi chủ sở hữu / đại diện thuê với ID: " + partyId));

        validateRangeAndOverlap(party.getUnitId(), req.getPartyRole(), req.getValidFrom(), req.getValidTo(), partyId);
        applyFields(party, req);
        UnitParty saved = unitPartyRepository.save(party);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.UNIT_PARTY_UPDATED)
                .targetType(AuditTargetType.UNIT_PARTY)
                .targetId(String.valueOf(saved.getId()))
                .details("Cập nhật " + saved.getPartyRole() + " '" + saved.getFullName() + "'")
                .clientIp(clientIp)
                .build());

        return unitService.toPartyResponse(saved, actorRole);
    }

    @Transactional
    public UnitPartyResponse endParty(Long partyId, EndUnitPartyRequest req,
                                      Long actorId, String actorUsername, String actorRole, String clientIp) {
        UnitParty party = unitPartyRepository.findById(partyId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy bản ghi chủ sở hữu / đại diện thuê với ID: " + partyId));
        if (req.getValidTo().isBefore(party.getValidFrom())) {
            throw BlueMoonException.badRequest("Ngày kết thúc hiệu lực không được trước ngày bắt đầu (" + party.getValidFrom() + ")");
        }
        party.setValidTo(req.getValidTo());
        UnitParty saved = unitPartyRepository.save(party);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.UNIT_PARTY_UPDATED)
                .targetType(AuditTargetType.UNIT_PARTY)
                .targetId(String.valueOf(saved.getId()))
                .details("Kết thúc hiệu lực " + saved.getPartyRole() + " '" + saved.getFullName() + "' vào ngày " + saved.getValidTo())
                .clientIp(clientIp)
                .build());

        return unitService.toPartyResponse(saved, actorRole);
    }

    private void validateRangeAndOverlap(Long unitId, PartyRole role, LocalDate from, LocalDate to, Long excludeId) {
        if (to != null && to.isBefore(from)) {
            throw BlueMoonException.badRequest("Ngày kết thúc hiệu lực không được trước ngày bắt đầu");
        }
        LocalDate effectiveTo = to != null ? to : MAX_DATE;
        List<UnitParty> overlaps = unitPartyRepository.findOverlaps(unitId, role, from, effectiveTo, excludeId);
        if (!overlaps.isEmpty()) {
            throw BlueMoonException.conflict("Khoảng hiệu lực bị chồng lấn với bản ghi " + role + " khác trên cùng căn hộ. Vui lòng kết thúc bản ghi cũ trước.");
        }
    }

    private void applyFields(UnitParty party, UnitPartyRequest req) {
        party.setPartyRole(req.getPartyRole());
        party.setFullName(req.getFullName().trim());
        party.setPhone(blankToNull(req.getPhone()));
        party.setEmail(blankToNull(req.getEmail()));
        party.setValidFrom(req.getValidFrom());
        party.setValidTo(req.getValidTo());

        String nid = nationalIdCrypto.normalize(req.getNationalId());
        if (nid != null) {
            NationalIdCrypto.Protected p = nationalIdCrypto.protect(nid);
            party.setNationalIdEnc(p.cipher());
            party.setNationalIdHash(p.hash());
            party.setNationalIdLast4(p.last4());
        } else {
            party.setNationalIdEnc(null);
            party.setNationalIdHash(null);
            party.setNationalIdLast4(null);
        }
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
