package com.bluemoon.prk.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.prk.dto.*;
import com.bluemoon.prk.entity.*;
import com.bluemoon.prk.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

/** UC-PRK-003 — Quản lý thẻ xe. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ParkingCardService {
    private final ParkingCardRepository cardRepository;
    private final VehicleRepository vehicleRepository;
    private final VehicleRegistrationRepository registrationRepository;
    private final PrkStatusHistoryRepository historyRepository;
    private final PrkServiceSupport support;

    @Transactional
    public ParkingCardResponse issue(ParkingCardIssueRequest request, Long actorId,
                                     String username, String role, String ip) {
        support.validateActor(actorId, username);
        requireRequest(request);
        var ctx = support.lockRegistration(request.getRegistrationId());
        requireEligible(ctx.vehicle(), ctx.registration());
        requireNoIssuedCard(ctx.vehicle().getId());
        String number = normalizeNumber(request.getCardNumber());
        requireUnusedNumber(number);
        ParkingCard card = create(ctx.vehicle(), ctx.registration(), number, null, actorId);
        record(card, null, "Cấp thẻ xe", "PARKING_CARD_ISSUED", actorId, username, role, ip);
        return response(card);
    }

    @Transactional
    public ParkingCardResponse revoke(Long id, ParkingCardRevokeRequest request, Long actorId,
                                      String username, String role, String ip) {
        support.validateActor(actorId, username);
        requireRequest(request);
        var ctx = support.lockCard(id);
        ParkingCard card = ctx.card();
        support.requireVersion(request.getVersion(), card.getVersion());
        requireIssued(card);
        String reason = support.optionalReason(request.getReason());
        card.setStatus(ParkingCardStatus.REVOKED);
        ParkingCard saved = cardRepository.saveAndFlush(card);
        record(saved, ParkingCardStatus.ISSUED, reason, "PARKING_CARD_REVOKED", actorId, username, role, ip);
        return response(saved);
    }

    @Transactional
    public ParkingCardResponse disable(Long id, ParkingCardDisableRequest request, Long actorId,
                                       String username, String role, String ip) {
        support.validateActor(actorId, username);
        requireRequest(request);
        requireLossStatus(request.getStatus());
        var ctx = support.lockCard(id);
        ParkingCard card = ctx.card();
        support.requireVersion(request.getVersion(), card.getVersion());
        requireIssued(card);
        String reason = support.optionalReason(request.getReason());
        card.setStatus(request.getStatus());
        ParkingCard saved = cardRepository.saveAndFlush(card);
        record(saved, ParkingCardStatus.ISSUED, reason, lossAction(saved.getStatus()), actorId, username, role, ip);
        return response(saved);
    }

    /** Replacement is atomic: old card loses validity and a new card is issued. */
    @Transactional
    public ParkingCardResponse replace(Long id, ParkingCardReplaceRequest request, Long actorId,
                                       String username, String role, String ip) {
        support.validateActor(actorId, username);
        requireRequest(request);
        requireLossStatus(request.getOldCardStatus());
        var ctx = support.lockCard(id);
        ParkingCard old = ctx.card();
        support.requireVersion(request.getVersion(), old.getVersion());
        requireEligible(ctx.vehicle(), ctx.registration());
        ParkingCardStatus previous = old.getStatus();
        if (previous != ParkingCardStatus.ISSUED && previous != request.getOldCardStatus())
            throw BlueMoonException.conflict("Chỉ cấp lại thẻ ISSUED hoặc thẻ LOST/DISABLED tương ứng");
        if (!cardRepository.findAllByReplacesCardId(old.getId()).isEmpty())
            throw BlueMoonException.conflict("Thẻ cũ đã được cấp lại");
        // Validate the new number before touching the old card.
        String number = normalizeNumber(request.getNewCardNumber());
        requireUnusedNumber(number);
        String reason = support.optionalReason(request.getReason());

        if (previous == ParkingCardStatus.ISSUED) {
            old.setStatus(request.getOldCardStatus());
            cardRepository.saveAndFlush(old);
        }
        requireNoIssuedCard(old.getVehicleId());
        ParkingCard fresh = create(ctx.vehicle(), ctx.registration(), number, old.getId(), actorId);

        // Both card writes succeeded before their history and audit are recorded.
        if (previous == ParkingCardStatus.ISSUED)
            record(old, previous, reason, lossAction(old.getStatus()), actorId, username, role, ip);
        record(fresh, null, reason == null ? "Cấp lại từ thẻ " + old.getCardNumber() : reason,
                "PARKING_CARD_REPLACED", actorId, username, role, ip);
        return response(fresh);
    }

    public ParkingCardResponse get(Long id) {
        return response(find(id));
    }

    public Page<ParkingCardResponse> search(Long vehicleId, Long registrationId,
                                            ParkingCardStatus status, String number, Pageable pageable) {
        if (vehicleId != null) {
            support.requireId(vehicleId);
            if (!vehicleRepository.existsById(vehicleId)) throw BlueMoonException.notFound("Không tìm thấy phương tiện");
        }
        if (registrationId != null) {
            support.requireId(registrationId);
            if (!registrationRepository.existsById(registrationId)) throw BlueMoonException.notFound("Không tìm thấy đăng ký");
        }
        String normalized = number == null || number.isBlank() ? null : normalizeNumber(number);
        return cardRepository.search(vehicleId, registrationId, status, normalized, pageable).map(this::response);
    }

    public Page<PrkStatusHistoryResponse> history(Long id, Pageable pageable) {
        find(id);
        return historyRepository.findByTargetTypeAndTargetIdOrderByEffectiveOnDescIdDesc(
                PrkHistoryTarget.PARKING_CARD, id, pageable).map(h -> PrkStatusHistoryResponse.builder()
                .id(h.getId()).targetType(h.getTargetType()).targetId(h.getTargetId())
                .vehicleId(h.getVehicleId()).previousStatus(h.getPreviousStatus()).newStatus(h.getNewStatus())
                .effectiveOn(h.getEffectiveOn()).reason(h.getReason()).changedBy(h.getChangedBy())
                .changedByUsername(h.getChangedByUsername()).recordedAt(h.getRecordedAt()).build());
    }

    private ParkingCard find(Long id) {
        support.requireId(id);
        return cardRepository.findById(id).orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy thẻ xe: " + id));
    }

    private void requireEligible(Vehicle vehicle, VehicleRegistration registration) {
        LocalDate today = support.today();
        if (vehicle.getStatus() != VehicleStatus.ACTIVE || registration.getStatus() != RegistrationStatus.APPROVED
                || !Objects.equals(vehicle.getId(), registration.getVehicleId())
                || !Objects.equals(vehicle.getUnitId(), registration.getUnitId())
                || registration.getEffectiveFrom() == null || registration.getEffectiveFrom().isAfter(today)
                || (registration.getEffectiveTo() != null && !today.isBefore(registration.getEffectiveTo()))) {
            throw BlueMoonException.conflict("Phương tiện phải ACTIVE và có đăng ký APPROVED còn hiệu lực");
        }
    }

    private void requireNoIssuedCard(Long vehicleId) {
        if (!cardRepository.findAllByVehicleIdAndStatus(vehicleId, ParkingCardStatus.ISSUED).isEmpty())
            throw BlueMoonException.conflict("Phương tiện đã có thẻ ISSUED");
    }

    private void requireUnusedNumber(String number) {
        if (cardRepository.existsByCardNumber(number))
            throw BlueMoonException.conflict("Số thẻ đã được sử dụng");
    }

    private void requireIssued(ParkingCard card) {
        if (card.getStatus() != ParkingCardStatus.ISSUED)
            throw BlueMoonException.conflict("Chỉ xử lý thẻ đang ISSUED");
    }

    private void requireLossStatus(ParkingCardStatus status) {
        if (status != ParkingCardStatus.LOST && status != ParkingCardStatus.DISABLED)
            throw BlueMoonException.badRequest("Chỉ chấp nhận trạng thái LOST hoặc DISABLED");
    }

    private void requireRequest(Object request) {
        if (request == null) throw BlueMoonException.badRequest("Thiếu dữ liệu yêu cầu");
    }

    private String normalizeNumber(String value) {
        if (value == null || value.isBlank()) throw BlueMoonException.badRequest("Số thẻ không được để trống");
        String number = value.trim().toUpperCase(Locale.ROOT);
        if (number.length() > 50 || !number.matches("[A-Z0-9-]+"))
            throw BlueMoonException.badRequest("Số thẻ chỉ gồm chữ cái, chữ số và dấu gạch ngang, tối đa 50 ký tự");
        return number;
    }

    private ParkingCard create(Vehicle vehicle, VehicleRegistration reg, String number, Long oldId, Long actorId) {
        ParkingCard card = new ParkingCard();
        card.setVehicleId(vehicle.getId());
        card.setRegistrationId(reg.getId());
        card.setCardNumber(number);
        card.setStatus(ParkingCardStatus.ISSUED);
        card.setIssuedAt(support.now());
        card.setIssuedBy(actorId);
        card.setReplacesCardId(oldId);
        try {
            return cardRepository.saveAndFlush(card);
        } catch (DataIntegrityViolationException ex) {
            // The table's unique card-number constraint is the final guard
            // for simultaneous issuance on different vehicles.
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof SQLException sql
                        && ("23505".equals(sql.getSQLState()) || sql.getErrorCode() == 1062))
                    throw BlueMoonException.conflict("Số thẻ đã được sử dụng");
            }
            throw ex;
        }
    }

    private String lossAction(ParkingCardStatus state) {
        return state == ParkingCardStatus.LOST ? "PARKING_CARD_LOST" : "PARKING_CARD_DISABLED";
    }

    private void record(ParkingCard card, ParkingCardStatus previous, String reason, String action,
                        Long actorId, String username, String role, String ip) {
        support.history(PrkHistoryTarget.PARKING_CARD, card.getId(), card.getVehicleId(),
                previous == null ? null : previous.name(), card.getStatus().name(), support.today(),
                reason, actorId, username);
        support.audit(action, "PARKING_CARD", card.getId(),
                "Thẻ " + card.getCardNumber() + ": " + card.getStatus()
                        + (reason == null ? "" : ". " + reason), actorId, username, role, ip);
    }

    private ParkingCardResponse response(ParkingCard c) {
        return ParkingCardResponse.builder().id(c.getId()).version(c.getVersion()).cardNumber(c.getCardNumber())
                .vehicleId(c.getVehicleId()).registrationId(c.getRegistrationId()).status(c.getStatus())
                .issuedAt(c.getIssuedAt()).issuedBy(c.getIssuedBy()).replacesCardId(c.getReplacesCardId())
                .createdAt(c.getCreatedAt()).updatedAt(c.getUpdatedAt()).build();
    }
}
