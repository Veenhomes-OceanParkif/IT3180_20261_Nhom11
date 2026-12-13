package com.bluemoon.prk.service;

import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.prk.entity.ParkingCard;
import com.bluemoon.prk.entity.ParkingCardStatus;
import com.bluemoon.prk.entity.PrkHistoryTarget;
import com.bluemoon.prk.entity.PrkStatusHistory;
import com.bluemoon.prk.entity.Vehicle;
import com.bluemoon.prk.entity.VehicleRegistration;
import com.bluemoon.prk.repository.ParkingCardRepository;
import com.bluemoon.prk.repository.PrkStatusHistoryRepository;
import com.bluemoon.prk.repository.VehicleRegistrationRepository;
import com.bluemoon.prk.repository.VehicleRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;

/**
 * EN: Internal helpers for registration and card services.
 *     Locking methods must run inside a service transaction.
 * VI: Tiện ích nội bộ cho service đăng ký và thẻ xe.
 *     Các hàm khóa phải chạy trong transaction của service.
 */
@Component
@RequiredArgsConstructor
public class PrkServiceSupport {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Asia/Ho_Chi_Minh");

    private final VehicleRepository vehicleRepository;
    private final VehicleRegistrationRepository registrationRepository;
    private final ParkingCardRepository cardRepository;
    private final PrkStatusHistoryRepository historyRepository;
    private final AuditLogger auditLogger;
    private final EntityManager entityManager;

    public record RegistrationContext(
            Vehicle vehicle,
            VehicleRegistration registration
    ) {}

    public record CardContext(
            Vehicle vehicle,
            VehicleRegistration registration,
            ParkingCard card
    ) {}

    public LocalDate today() {
        return LocalDate.now(BUSINESS_ZONE);
    }

    public LocalDateTime now() {
        return LocalDateTime.now(BUSINESS_ZONE);
    }

    public void validateActor(Long actorId, String username) {
        if (actorId == null || actorId <= 0
                || username == null || username.isBlank()
                || username.length() > 50) {
            throw BlueMoonException.forbidden(
                    "Thông tin người thực hiện không hợp lệ"
            );
        }
    }

    public void requireId(Long id) {
        if (id == null || id <= 0) {
            throw BlueMoonException.badRequest("ID không hợp lệ");
        }
    }

    public void requireVersion(Long expected, Long actual) {
        if (expected == null || expected < 0) {
            throw BlueMoonException.badRequest(
                    "Thiếu phiên bản dữ liệu hợp lệ"
            );
        }

        if (!Objects.equals(expected, actual)) {
            throw BlueMoonException.conflict(
                    "Dữ liệu đã thay đổi. Vui lòng tải lại trước khi xử lý"
            );
        }
    }

    /**
     * EN: Temporary implementation boundary, not an SRS business rule.
     * VI: Giới hạn tạm thời của bản triển khai, không phải quy tắc SRS.
     */
    public void requireToday(LocalDate date) {
        if (date == null || !date.equals(today())) {
            throw BlueMoonException.badRequest(
                    "Phiên bản hiện tại chỉ hỗ trợ ngày hiệu lực hôm nay"
            );
        }
    }

    public String optionalReason(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String reason = value.trim();
        if (reason.length() > 500) {
            throw BlueMoonException.badRequest(
                    "Lý do không được vượt quá 500 ký tự"
            );
        }
        return reason;
    }

    public String requiredReason(String value) {
        String reason = optionalReason(value);
        if (reason == null) {
            throw BlueMoonException.badRequest(
                    "Vui lòng nhập lý do từ chối"
            );
        }
        return reason;
    }

    public Vehicle lockVehicle(Long id) {
        requireId(id);

        Vehicle vehicle = vehicleRepository.findByIdForUpdate(id)
                .orElseThrow(() -> BlueMoonException.notFound(
                        "Không tìm thấy phương tiện: " + id
                ));

        // EN: Refresh any previously cached entity after acquiring the lock.
        // VI: Làm mới thực thể đã được cache sau khi lấy khóa.
        entityManager.refresh(vehicle, LockModeType.PESSIMISTIC_WRITE);
        return vehicle;
    }

    /**
     * EN: Consistent lock order: vehicle, then registration.
     * VI: Thứ tự khóa thống nhất: phương tiện, sau đó đăng ký.
     */
    public RegistrationContext lockRegistration(Long id) {
        requireId(id);

        VehicleRegistration registration = registrationRepository
                .findById(id)
                .orElseThrow(() -> BlueMoonException.notFound(
                        "Không tìm thấy đăng ký: " + id
                ));

        Vehicle vehicle = lockVehicle(registration.getVehicleId());

        entityManager.refresh(
                registration, LockModeType.PESSIMISTIC_WRITE
        );

        if (!Objects.equals(vehicle.getId(), registration.getVehicleId())) {
            throw BlueMoonException.conflict(
                    "Liên kết đăng ký và phương tiện không hợp lệ"
            );
        }

        return new RegistrationContext(vehicle, registration);
    }

    /**
     * EN: Consistent lock order: vehicle, registration, then card.
     * VI: Thứ tự khóa thống nhất: phương tiện, đăng ký, sau đó thẻ.
     */
    public CardContext lockCard(Long id) {
        requireId(id);

        ParkingCard card = cardRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound(
                        "Không tìm thấy thẻ xe: " + id
                ));

        RegistrationContext context =
                lockRegistration(card.getRegistrationId());

        entityManager.refresh(card, LockModeType.PESSIMISTIC_WRITE);

        if (!Objects.equals(card.getVehicleId(), context.vehicle().getId())
                || !Objects.equals(
                        card.getRegistrationId(),
                        context.registration().getId()
                )) {
            throw BlueMoonException.conflict(
                    "Liên kết thẻ, đăng ký và phương tiện không hợp lệ"
            );
        }

        return new CardContext(
                context.vehicle(), context.registration(), card
        );
    }

    /**
     * Invalidate issued cards on vehicle deactivation/cancellation.
     * Caller must hold the vehicle write lock and be inside its transaction.
     */
    public void disableIssuedCards(Long vehicleId, String reason, Long actorId,
                                   String actorUsername, String actorRole, String clientIp) {
        for (ParkingCard card : cardRepository.findAllByVehicleIdAndStatus(vehicleId, ParkingCardStatus.ISSUED)) {
            card.setStatus(ParkingCardStatus.DISABLED);
            cardRepository.saveAndFlush(card);
            history(PrkHistoryTarget.PARKING_CARD, card.getId(), vehicleId,
                    ParkingCardStatus.ISSUED.name(), ParkingCardStatus.DISABLED.name(),
                    today(), reason, actorId, actorUsername);
            audit("PARKING_CARD_DISABLED", "PARKING_CARD", card.getId(),
                    "Vô hiệu hóa thẻ " + card.getCardNumber() + ": " + reason,
                    actorId, actorUsername, actorRole, clientIp);
        }
    }

    /**
     * EN: Business history participates in the caller's transaction.
     * VI: Lịch sử nghiệp vụ tham gia transaction của hàm gọi.
     */
    public void history(
            PrkHistoryTarget targetType,
            Long targetId,
            Long vehicleId,
            String previousStatus,
            String newStatus,
            LocalDate effectiveOn,
            String reason,
            Long actorId,
            String actorUsername
    ) {
        PrkStatusHistory history = new PrkStatusHistory();
        history.setTargetType(targetType);
        history.setTargetId(targetId);
        history.setVehicleId(vehicleId);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setEffectiveOn(effectiveOn);
        history.setReason(reason);
        history.setChangedBy(actorId);
        history.setChangedByUsername(actorUsername);

        historyRepository.save(history);
    }

    /**
     * EN: Reuse the team's existing audit interface.
     *     Its independent transaction behavior is unchanged.
     * VI: Tái sử dụng interface Audit hiện có của nhóm.
     *     Không thay đổi cơ chế transaction độc lập của Audit.
     */
    public void audit(
            String action,
            String targetType,
            Long targetId,
            String details,
            Long actorId,
            String actorUsername,
            String actorRole,
            String clientIp
    ) {
        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(action)
                .targetType(targetType)
                .targetId(String.valueOf(targetId))
                .details(details)
                .clientIp(clientIp)
                .build());
    }
}