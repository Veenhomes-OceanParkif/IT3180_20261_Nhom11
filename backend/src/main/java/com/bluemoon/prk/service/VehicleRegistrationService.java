package com.bluemoon.prk.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.prk.dto.VehicleRegistrationApproveRequest;
import com.bluemoon.prk.dto.PrkStatusHistoryResponse;
import com.bluemoon.prk.repository.PrkStatusHistoryRepository;
import org.springframework.dao.DataIntegrityViolationException;
import com.bluemoon.prk.dto.VehicleRegistrationCancelRequest;
import com.bluemoon.prk.dto.VehicleRegistrationCreateRequest;
import com.bluemoon.prk.dto.VehicleRegistrationRejectRequest;
import com.bluemoon.prk.dto.VehicleRegistrationResponse;
import com.bluemoon.prk.entity.PrkHistoryTarget;
import com.bluemoon.prk.entity.RegistrationStatus;
import com.bluemoon.prk.entity.Vehicle;
import com.bluemoon.prk.entity.VehicleRegistration;
import com.bluemoon.prk.entity.VehicleStatus;
import com.bluemoon.prk.repository.VehicleRegistrationRepository;
import com.bluemoon.prk.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Locale;
import java.util.Set;

/**
 * EN: Vehicle registration workflow — UC-PRK-002.
 * VI: Quy trình đăng ký phương tiện — UC-PRK-002.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VehicleRegistrationService {

    private final VehicleRegistrationRepository registrationRepository;
    private final VehicleRepository vehicleRepository;
    private final PrkServiceSupport support;
    private final PrkStatusHistoryRepository historyRepository;

    @Transactional
    public VehicleRegistrationResponse createRegistration(
            VehicleRegistrationCreateRequest request,
            Long actorId,
            String actorUsername,
            String actorRole,
            String clientIp
    ) {
        support.validateActor(actorId, actorUsername);
        requireRequest(request);

        Vehicle vehicle = support.lockVehicle(request.getVehicleId());

        // EN: Serialize creation for this vehicle and prevent duplicate requests.
        // VI: Tuần tự hóa việc tạo đăng ký cho xe và ngăn yêu cầu trùng.
        if (registrationRepository.existsByVehicleIdAndStatusIn(
                vehicle.getId(),
                Set.of(RegistrationStatus.PENDING, RegistrationStatus.APPROVED)
        )) {
            throw BlueMoonException.conflict(
                    "Phương tiện đã có đăng ký PENDING hoặc APPROVED"
            );
        }

        if (vehicle.getStatus() != VehicleStatus.INACTIVE) {
            throw BlueMoonException.conflict("Chỉ tiếp nhận đăng ký mới cho phương tiện INACTIVE");
        }

        VehicleRegistration registration = new VehicleRegistration();
        registration.setVehicleId(vehicle.getId());
        registration.setUnitId(vehicle.getUnitId());
        registration.setSubmittedBy(actorId);
        registration.setStatus(RegistrationStatus.PENDING);

        VehicleRegistration saved =
                registrationRepository.saveAndFlush(registration);

        recordRegistrationChange(
                saved, null, "Tiếp nhận đăng ký",
                actorId, actorUsername, actorRole, clientIp,
                "REGISTRATION_CREATED"
        );

        return toResponse(saved);
    }

    @Transactional
    public VehicleRegistrationResponse approveRegistration(
            Long registrationId,
            VehicleRegistrationApproveRequest request,
            Long actorId,
            String actorUsername,
            String actorRole,
            String clientIp
    ) {
        support.validateActor(actorId, actorUsername);
        requireRequest(request);
        support.requireToday(request.getEffectiveFrom());

        var context = support.lockRegistration(registrationId);
        VehicleRegistration registration = context.registration();
        Vehicle vehicle = context.vehicle();

        support.requireVersion(request.getVersion(), registration.getVersion());
        requirePending(registration);

        if (!Objects.equals(registration.getUnitId(), vehicle.getUnitId())) {
            throw BlueMoonException.conflict(
                    "Căn hộ của phương tiện không khớp với đăng ký"
            );
        }

        if (registrationRepository.existsByVehicleIdAndStatus(
                vehicle.getId(), RegistrationStatus.APPROVED
        )) {
            throw BlueMoonException.conflict(
                    "Phương tiện đã có một đăng ký APPROVED khác"
            );
        }

        // EN: Recheck plate uniqueness at activation, not only at creation.
        // VI: Kiểm tra lại biển số khi kích hoạt, không chỉ lúc tạo xe.
        if (vehicleRepository.existsByPlateNumberIgnoreCaseAndStatusAndIdNot(
                vehicle.getPlateNumber(),
                VehicleStatus.ACTIVE,
                vehicle.getId()
        )) {
            throw BlueMoonException.conflict(
                    "Biển số đã được phương tiện ACTIVE khác sử dụng"
            );
        }

        registration.setStatus(RegistrationStatus.APPROVED);
        registration.setReviewedBy(actorId);
        registration.setReviewedAt(support.now());
        registration.setEffectiveFrom(request.getEffectiveFrom());

        changeVehicleStatus(
                vehicle, VehicleStatus.ACTIVE,
                "Phê duyệt đăng ký " + registrationId,
                actorId, actorUsername
        );

        VehicleRegistration saved =
                registrationRepository.saveAndFlush(registration);

        recordRegistrationChange(
                saved, RegistrationStatus.PENDING, "Phê duyệt đăng ký",
                actorId, actorUsername, actorRole, clientIp,
                "REGISTRATION_APPROVED"
        );

        return toResponse(saved);
    }

    @Transactional
    public VehicleRegistrationResponse rejectRegistration(
            Long registrationId,
            VehicleRegistrationRejectRequest request,
            Long actorId,
            String actorUsername,
            String actorRole,
            String clientIp
    ) {
        support.validateActor(actorId, actorUsername);
        requireRequest(request);

        String reason = support.requiredReason(request.getRejectionReason());
        var context = support.lockRegistration(registrationId);
        VehicleRegistration registration = context.registration();

        support.requireVersion(request.getVersion(), registration.getVersion());
        requirePending(registration);

        registration.setStatus(RegistrationStatus.REJECTED);
        registration.setReviewedBy(actorId);
        registration.setReviewedAt(support.now());
        registration.setRejectionReason(reason);

        VehicleRegistration saved =
                registrationRepository.saveAndFlush(registration);

        recordRegistrationChange(
                saved, RegistrationStatus.PENDING, reason,
                actorId, actorUsername, actorRole, clientIp,
                "REGISTRATION_REJECTED"
        );

        return toResponse(saved);
    }

    @Transactional
    public VehicleRegistrationResponse cancelRegistration(
            Long registrationId,
            VehicleRegistrationCancelRequest request,
            Long actorId,
            String actorUsername,
            String actorRole,
            String clientIp
    ) {
        support.validateActor(actorId, actorUsername);
        requireRequest(request);
        support.requireToday(request.getEffectiveOn());

        String reason = support.optionalReason(request.getCancellationReason());
        var context = support.lockRegistration(registrationId);
        VehicleRegistration registration = context.registration();

        support.requireVersion(request.getVersion(), registration.getVersion());

        RegistrationStatus previous = registration.getStatus();
        if (previous != RegistrationStatus.PENDING
                && previous != RegistrationStatus.APPROVED) {
            throw BlueMoonException.conflict(
                    "Chỉ có thể hủy đăng ký PENDING hoặc APPROVED"
            );
        }

        if (registration.getEffectiveFrom() != null
                && request.getEffectiveOn().isBefore(
                        registration.getEffectiveFrom()
                )) {
            throw BlueMoonException.badRequest(
                    "Ngày hủy không được trước ngày bắt đầu hiệu lực"
            );
        }

        registration.setStatus(RegistrationStatus.CANCELLED);
        registration.setCancelledBy(actorId);
        registration.setCancelledAt(support.now());
        registration.setCancellationReason(reason);

        /*
         * EN: Preserve approval data. An approved registration's end is
         *     exclusive under the current proposed date convention.
         * VI: Giữ dữ liệu phê duyệt. Ngày kết thúc của đăng ký đã duyệt
         *     không được tính theo quy ước ngày hiện đang đề xuất.
         */
        if (previous == RegistrationStatus.APPROVED) {
            registration.setEffectiveTo(request.getEffectiveOn());
        }

        changeVehicleStatus(
                context.vehicle(), VehicleStatus.INACTIVE,
                "Hủy đăng ký " + registrationId,
                actorId, actorUsername
        );

        VehicleRegistration saved =
                registrationRepository.saveAndFlush(registration);

        support.disableIssuedCards(context.vehicle().getId(), "Đăng ký phương tiện đã bị hủy",
                actorId, actorUsername, actorRole, clientIp);

        recordRegistrationChange(
                saved, previous, reason,
                actorId, actorUsername, actorRole, clientIp,
                "REGISTRATION_CANCELLED"
        );

        return toResponse(saved);
    }

    public VehicleRegistrationResponse getRegistration(Long id) {
        support.requireId(id);
        return registrationRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> BlueMoonException.notFound(
                        "Không tìm thấy đăng ký: " + id
                ));
    }

    public Page<VehicleRegistrationResponse> listByVehicle(
            Long vehicleId,
            Pageable pageable
    ) {
        support.requireId(vehicleId);
        return registrationRepository
                .findByVehicleIdOrderByCreatedAtDescIdDesc(vehicleId, pageable)
                .map(this::toResponse);
    }

    public Page<VehicleRegistrationResponse> listByStatus(
            RegistrationStatus status,
            Pageable pageable
    ) {
        if (status == null) {
            throw BlueMoonException.badRequest("Thiếu trạng thái đăng ký");
        }

        return registrationRepository.findByStatus(status, pageable)
                .map(this::toResponse);
    }

    /** List registrations using any combination of vehicle/unit/status filters. */
    public Page<VehicleRegistrationResponse> searchRegistrations(Long vehicleId, Long unitId,
                                                                 RegistrationStatus status, Pageable pageable) {
        if (vehicleId != null) {
            support.requireId(vehicleId);
            if (!vehicleRepository.existsById(vehicleId)) {
                throw BlueMoonException.notFound("Không tìm thấy phương tiện: " + vehicleId);
            }
        }
        if (unitId != null) support.requireId(unitId);
        return registrationRepository.search(vehicleId, unitId, status, pageable).map(this::toResponse);
    }

    public Page<PrkStatusHistoryResponse> getRegistrationHistory(Long id, Pageable pageable) {
        getRegistration(id);
        return historyRepository.findByTargetTypeAndTargetIdOrderByEffectiveOnDescIdDesc(
                PrkHistoryTarget.REGISTRATION, id, pageable)
                .map(h -> PrkStatusHistoryResponse.builder()
                        .id(h.getId()).targetType(h.getTargetType()).targetId(h.getTargetId())
                        .vehicleId(h.getVehicleId()).previousStatus(h.getPreviousStatus())
                        .newStatus(h.getNewStatus()).effectiveOn(h.getEffectiveOn()).reason(h.getReason())
                        .changedBy(h.getChangedBy()).changedByUsername(h.getChangedByUsername())
                        .recordedAt(h.getRecordedAt()).build());
    }

    private void requirePending(VehicleRegistration registration) {
        if (registration.getStatus() != RegistrationStatus.PENDING) {
            throw BlueMoonException.conflict(
                    "Đăng ký đã được xử lý, không thể duyệt hoặc từ chối lại"
            );
        }
    }

    private void requireRequest(Object request) {
        if (request == null) {
            throw BlueMoonException.badRequest("Thiếu dữ liệu yêu cầu");
        }
    }

    private void changeVehicleStatus(
            Vehicle vehicle,
            VehicleStatus target,
            String reason,
            Long actorId,
            String actorUsername
    ) {
        VehicleStatus previous = vehicle.getStatus();
        if (previous == target) {
            return;
        }

        vehicle.setStatus(target);
        try {
            vehicleRepository.saveAndFlush(vehicle);
        } catch (DataIntegrityViolationException ex) {
            // Two different vehicles can attempt concurrent activation with the
            // same plate; Phase 1's unique key is the final authority.
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause.getMessage() != null &&
                        cause.getMessage().toLowerCase(Locale.ROOT).contains("uk_prk_active_plate")) {
                    throw BlueMoonException.conflict("Biển số đã được phương tiện ACTIVE khác sử dụng");
                }
            }
            throw ex;
        }

        support.history(
                PrkHistoryTarget.VEHICLE,
                vehicle.getId(),
                vehicle.getId(),
                previous.name(),
                target.name(),
                support.today(),
                reason,
                actorId,
                actorUsername
        );
    }

    private void recordRegistrationChange(
            VehicleRegistration registration,
            RegistrationStatus previous,
            String reason,
            Long actorId,
            String actorUsername,
            String actorRole,
            String clientIp,
            String action
    ) {
        support.history(
                PrkHistoryTarget.REGISTRATION,
                registration.getId(),
                registration.getVehicleId(),
                previous == null ? null : previous.name(),
                registration.getStatus().name(),
                support.today(),
                reason,
                actorId,
                actorUsername
        );

        support.audit(
                action,
                "VEHICLE_REGISTRATION",
                registration.getId(),
                "Đăng ký xe " + registration.getVehicleId()
                        + ": " + registration.getStatus().name()
                        + (reason == null ? "" : ". " + reason),
                actorId,
                actorUsername,
                actorRole,
                clientIp
        );
    }

    private VehicleRegistrationResponse toResponse(
            VehicleRegistration registration
    ) {
        return VehicleRegistrationResponse.builder()
                .id(registration.getId())
                .version(registration.getVersion())
                .vehicleId(registration.getVehicleId())
                .unitId(registration.getUnitId())
                .status(registration.getStatus())
                .submittedBy(registration.getSubmittedBy())
                .reviewedBy(registration.getReviewedBy())
                .reviewedAt(registration.getReviewedAt())
                .rejectionReason(registration.getRejectionReason())
                .effectiveFrom(registration.getEffectiveFrom())
                .effectiveTo(registration.getEffectiveTo())
                .cancelledBy(registration.getCancelledBy())
                .cancelledAt(registration.getCancelledAt())
                .cancellationReason(registration.getCancellationReason())
                .createdAt(registration.getCreatedAt())
                .updatedAt(registration.getUpdatedAt())
                .build();
    }
}