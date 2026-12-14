package com.bluemoon.prk.service;

import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.HouseholdQueryService;
import com.bluemoon.prk.dto.PrkStatusHistoryResponse;
import com.bluemoon.prk.dto.VehicleCreateRequest;
import com.bluemoon.prk.dto.VehicleDetailsHistoryResponse;
import org.springframework.dao.DataIntegrityViolationException;
import com.bluemoon.prk.dto.VehicleResponse;
import com.bluemoon.prk.dto.VehicleStatusChangeRequest;
import com.bluemoon.prk.dto.VehicleUpdateRequest;
import com.bluemoon.prk.entity.PrkHistoryTarget;
import com.bluemoon.prk.entity.PrkStatusHistory;
import com.bluemoon.prk.entity.Vehicle;
import com.bluemoon.prk.entity.VehicleDetailsHistory;
import com.bluemoon.prk.entity.VehicleStatus;
import com.bluemoon.prk.repository.PrkStatusHistoryRepository;
import com.bluemoon.prk.repository.VehicleDetailsHistoryRepository;
import com.bluemoon.prk.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * EN: Vehicle management — UC-PRK-001.
 *     Reuses HOM through its public interface and AAS audit logging.
 *
 * VI: Quản lý phương tiện — UC-PRK-001.
 *     Sử dụng interface công khai của HOM và dịch vụ Audit của AAS.
 *
 * EN: Activation belongs to registration approval, not this service.
 *     No physical deletion of vehicles or history is performed.
 *
 * VI: Kích hoạt xe thuộc luồng phê duyệt đăng ký.
 *     Không xóa vật lý phương tiện hoặc lịch sử.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VehicleService {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Asia/Ho_Chi_Minh");

    /*
     * EN: Initial catalogue proposed from the supplied SRS.
     *     Confirm these codes with FIN before integration.
     * VI: Danh mục ban đầu đề xuất từ SRS đã cung cấp.
     *     Thống nhất mã với FIN trước khi tích hợp.
     */
    private static final Set<String> VEHICLE_TYPE_CODES =
            Set.of("MOTORBIKE", "CAR");

    private final VehicleRepository vehicleRepository;
    private final VehicleDetailsHistoryRepository detailsHistoryRepository;
    private final PrkStatusHistoryRepository statusHistoryRepository;
    private final HouseholdQueryService householdQueryService;
    private final AuditLogger auditLogger;
    private final PrkServiceSupport support;

    /**
     * EN: Create an INACTIVE vehicle and its initial history.
     *     Staff must confirm when the apartment has no active household.
     *
     * VI: Tạo phương tiện INACTIVE và lịch sử ban đầu.
     *     Nhân viên phải xác nhận khi căn hộ chưa có hộ ACTIVE.
     */
    @Transactional
    public VehicleResponse createVehicle(
            VehicleCreateRequest request,
            Long actorId,
            String actorUsername,
            String actorRole,
            String clientIp
    ) {
        validateActor(actorId, actorUsername);
        if (request == null) {
            throw BlueMoonException.badRequest(
                    "Thiếu thông tin phương tiện"
            );
        }

        LocalDate today = businessToday();
        var unit = requireUnit(request.getUnitId());

        String plate = normalizePlate(request.getPlateNumber());
        String typeCode = normalizeVehicleType(
                request.getVehicleTypeCode()
        );
        String brand = optionalText(request.getBrand(), 100, "Hãng xe");
        String color = optionalText(request.getColor(), 50, "Màu xe");

        // EN: UC-PRK-001 rejects a plate used by another ACTIVE vehicle.
        // VI: UC-PRK-001 từ chối biển số đang được xe ACTIVE khác sử dụng.
        if (vehicleRepository.existsByPlateNumberIgnoreCaseAndStatus(
                plate, VehicleStatus.ACTIVE
        )) {
            throw BlueMoonException.conflict(
                    "Biển số đã được một phương tiện ACTIVE sử dụng"
            );
        }

        boolean hasActiveHousehold = householdQueryService
                .findActiveHouseholdOfUnit(unit.unitId(), today)
                .isPresent();

        if (!hasActiveHousehold
                && !request.isConfirmWithoutActiveHousehold()) {
            throw BlueMoonException.conflict(
                    "Căn hộ chưa có hộ gia đình ACTIVE. "
                            + "Vui lòng xác nhận trước khi lưu phương tiện"
            );
        }

        Vehicle vehicle = new Vehicle();
        vehicle.setUnitId(unit.unitId());
        vehicle.setPlateNumber(plate);
        vehicle.setVehicleTypeCode(typeCode);
        vehicle.setBrand(brand);
        vehicle.setColor(color);

        // EN: Initial-state convention; approval will activate the vehicle.
        // VI: Quy ước trạng thái ban đầu; phê duyệt sẽ kích hoạt xe.
        vehicle.setStatus(VehicleStatus.INACTIVE);

        Vehicle saved = saveVehicle(vehicle);

        saveDetailsHistory(
                saved, today, actorId, actorUsername, "Tạo phương tiện"
        );

        saveStatusHistory(
                saved.getId(),
                null,
                VehicleStatus.INACTIVE,
                today,
                "Tạo phương tiện",
                actorId,
                actorUsername
        );

        writeAudit(
                "VEHICLE_CREATED",
                saved.getId(),
                "Tạo phương tiện " + saved.getPlateNumber()
                        + " tại căn hộ " + unit.unitCode(),
                actorId,
                actorUsername,
                actorRole,
                clientIp
        );

        String warning = hasActiveHousehold
                ? null
                : "Căn hộ chưa có hộ gia đình ACTIVE; "
                    + "nhân viên đã xác nhận lưu phương tiện";

        return toResponse(saved, unit.unitCode(), warning);
    }

    /**
     * EN: Replace editable details and append a complete snapshot.
     *     Apartment transfers are not implemented in this operation.
     *
     * VI: Cập nhật thông tin cho phép sửa và thêm bản chụp đầy đủ.
     *     Thao tác này chưa hỗ trợ chuyển xe sang căn hộ khác.
     */
    @Transactional
    public VehicleResponse updateVehicle(
            Long vehicleId,
            VehicleUpdateRequest request,
            Long actorId,
            String actorUsername,
            String actorRole,
            String clientIp
    ) {
        validateActor(actorId, actorUsername);
        if (request == null) {
            throw BlueMoonException.badRequest(
                    "Thiếu thông tin cập nhật phương tiện"
            );
        }

        requireToday(request.getEffectiveOn());

        Vehicle vehicle = requireVehicleForUpdate(vehicleId);
        validateVersion(request.getVersion(), vehicle.getVersion());

        String plate = normalizePlate(request.getPlateNumber());
        String typeCode = normalizeVehicleType(
                request.getVehicleTypeCode()
        );
        String brand = optionalText(request.getBrand(), 100, "Hãng xe");
        String color = optionalText(request.getColor(), 50, "Màu xe");

        boolean plateChanged = !plate.equals(vehicle.getPlateNumber());

        /*
         * EN: Recheck active conflicts when changing a plate or editing
         *     an active vehicle. Database constraints are also required
         *     to protect against concurrent changes to different vehicles.
         *
         * VI: Kiểm tra trùng biển số khi đổi biển số hoặc sửa xe ACTIVE.
         *     Cần thêm ràng buộc CSDL để chống cập nhật đồng thời
         *     trên các phương tiện khác nhau.
         */
        if ((plateChanged || vehicle.getStatus() == VehicleStatus.ACTIVE)
                && vehicleRepository
                .existsByPlateNumberIgnoreCaseAndStatusAndIdNot(
                        plate,
                        VehicleStatus.ACTIVE,
                        vehicle.getId()
                )) {
            throw BlueMoonException.conflict(
                    "Biển số đã được một phương tiện ACTIVE khác sử dụng"
            );
        }

        boolean changed = plateChanged
                || !Objects.equals(typeCode, vehicle.getVehicleTypeCode())
                || !Objects.equals(brand, vehicle.getBrand())
                || !Objects.equals(color, vehicle.getColor());

        var unit = requireUnit(vehicle.getUnitId());

        if (!changed) {
            return toResponse(vehicle, unit.unitCode(), null);
        }

        vehicle.setPlateNumber(plate);
        vehicle.setVehicleTypeCode(typeCode);
        vehicle.setBrand(brand);
        vehicle.setColor(color);

        /*
         * EN: Flush before returning so the response includes
         *     the updated optimistic-lock version.
         * VI: Flush trước khi trả kết quả để response chứa
         *     phiên bản khóa lạc quan đã cập nhật.
         */
        Vehicle saved = saveVehicle(vehicle);

        saveDetailsHistory(
                saved,
                request.getEffectiveOn(),
                actorId,
                actorUsername,
                "Cập nhật thông tin phương tiện"
        );

        writeAudit(
                "VEHICLE_UPDATED",
                saved.getId(),
                "Cập nhật phương tiện " + saved.getPlateNumber(),
                actorId,
                actorUsername,
                actorRole,
                clientIp
        );

        return toResponse(saved, unit.unitCode(), null);
    }

    /**
     * EN: Deactivate an existing ACTIVE vehicle.
     *     Does not delete the vehicle, registration or cards; issued cards are disabled.
     *     Does not expose a shortcut for activation.
     *
     * VI: Ngừng hoạt động một phương tiện ACTIVE.
     *     Không xóa xe, đăng ký hoặc thẻ; vô hiệu hóa thẻ đã cấp.
     *     Không cung cấp đường tắt để kích hoạt xe.
     */
    @Transactional
    public VehicleResponse deactivateVehicle(
            Long vehicleId,
            VehicleStatusChangeRequest request,
            Long actorId,
            String actorUsername,
            String actorRole,
            String clientIp
    ) {
        validateActor(actorId, actorUsername);
        if (request == null) {
            throw BlueMoonException.badRequest(
                    "Thiếu thông tin thay đổi trạng thái"
            );
        }

        if (request.getStatus() != VehicleStatus.INACTIVE) {
            throw BlueMoonException.badRequest(
                    "Thao tác này chỉ hỗ trợ ngừng hoạt động phương tiện. "
                            + "Kích hoạt xe phải thông qua phê duyệt đăng ký"
            );
        }

        requireToday(request.getEffectiveOn());

        String reason = optionalText(
                request.getReason(), 500, "Lý do"
        );

        Vehicle vehicle = requireVehicleForUpdate(vehicleId);
        validateVersion(request.getVersion(), vehicle.getVersion());

        if (vehicle.getStatus() != VehicleStatus.ACTIVE) {
            throw BlueMoonException.conflict(
                    "Phương tiện đã ở trạng thái INACTIVE"
            );
        }

        var unit = requireUnit(vehicle.getUnitId());
        VehicleStatus previousStatus = vehicle.getStatus();

        vehicle.setStatus(VehicleStatus.INACTIVE);
        Vehicle saved = saveVehicle(vehicle);

        saveStatusHistory(
                saved.getId(),
                previousStatus,
                VehicleStatus.INACTIVE,
                request.getEffectiveOn(),
                reason,
                actorId,
                actorUsername
        );

        support.disableIssuedCards(saved.getId(), "Phương tiện ngừng hoạt động",
                actorId, actorUsername, actorRole, clientIp);

        writeAudit(
                "VEHICLE_DEACTIVATED",
                saved.getId(),
                "Ngừng hoạt động phương tiện " + saved.getPlateNumber()
                        + (reason == null ? "" : ". Lý do: " + reason),
                actorId,
                actorUsername,
                actorRole,
                clientIp
        );

        return toResponse(saved, unit.unitCode(), null);
    }

    // EN: Retrieve one vehicle.
    // VI: Lấy thông tin một phương tiện.
    public VehicleResponse getVehicle(Long vehicleId) {
        validateId(vehicleId, "phương tiện");

        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> BlueMoonException.notFound(
                        "Không tìm thấy phương tiện với ID: " + vehicleId
                ));

        return toResponse(vehicle);
    }

    /*
     * EN: These listing methods use the existing repository methods.
     *     Combined filtering is available through searchVehicles below.
     * VI: Các hàm liệt kê dùng phương thức repository hiện có.
     *     Lọc kết hợp sử dụng searchVehicles bên dưới.
     */
    public Page<VehicleResponse> listVehicles(Pageable pageable) {
        return vehicleRepository.findAll(pageable)
                .map(this::toResponse);
    }

    public Page<VehicleResponse> listVehiclesByUnit(
            Long unitId,
            Pageable pageable
    ) {
        requireUnit(unitId);
        return vehicleRepository.findByUnitId(unitId, pageable)
                .map(this::toResponse);
    }

    public Page<VehicleResponse> listVehiclesByStatus(
            VehicleStatus status,
            Pageable pageable
    ) {
        if (status == null) {
            throw BlueMoonException.badRequest(
                    "Vui lòng chọn trạng thái phương tiện"
            );
        }

        return vehicleRepository.findByStatus(status, pageable)
                .map(this::toResponse);
    }

    public Page<VehicleResponse> listVehiclesByUnitAndStatus(
            Long unitId,
            VehicleStatus status,
            Pageable pageable
    ) {
        requireUnit(unitId);
        if (status == null) {
            throw BlueMoonException.badRequest(
                    "Vui lòng chọn trạng thái phương tiện"
            );
        }

        return vehicleRepository.findByUnitIdAndStatus(
                unitId, status, pageable
        ).map(this::toResponse);
    }

    // EN: Search by a partial plate number.
    // VI: Tìm kiếm theo một phần biển số.
    public Page<VehicleResponse> searchByPlate(
            String plateQuery,
            Pageable pageable
    ) {
        String normalizedQuery = normalizePlate(plateQuery);

        return vehicleRepository.findByPlateNumberContainingIgnoreCase(
                normalizedQuery, pageable
        ).map(this::toResponse);
    }

    // EN: Read vehicle status history only.
    // VI: Chỉ đọc lịch sử trạng thái của phương tiện.
    public Page<PrkStatusHistoryResponse> getVehicleStatusHistory(
            Long vehicleId,
            Pageable pageable
    ) {
        getVehicle(vehicleId);

        return statusHistoryRepository
                .findByTargetTypeAndTargetIdOrderByEffectiveOnDescIdDesc(
                        PrkHistoryTarget.VEHICLE,
                        vehicleId,
                        pageable
                )
                .map(this::toHistoryResponse);
    }

    /** Combined search required by UC-PRK-001; all filters are optional. */
    public Page<VehicleResponse> searchVehicles(Long unitId, VehicleStatus status,
                                                String plate, Pageable pageable) {
        if (unitId != null) requireUnit(unitId);
        String normalized = plate == null || plate.isBlank() ? null : normalizePlate(plate);
        return vehicleRepository.search(unitId, status, normalized, pageable).map(this::toResponse);
    }

    public Page<VehicleDetailsHistoryResponse> getVehicleDetailsHistory(Long vehicleId, Pageable pageable) {
        getVehicle(vehicleId);
        return detailsHistoryRepository.findByVehicleIdOrderByEffectiveOnDescIdDesc(vehicleId, pageable)
                .map(h -> VehicleDetailsHistoryResponse.builder()
                        .id(h.getId()).vehicleId(h.getVehicleId()).unitId(h.getUnitId())
                        .plateNumber(h.getPlateNumber()).vehicleTypeCode(h.getVehicleTypeCode())
                        .brand(h.getBrand()).color(h.getColor()).effectiveOn(h.getEffectiveOn())
                        .recordedAt(h.getRecordedAt()).changedBy(h.getChangedBy())
                        .changedByUsername(h.getChangedByUsername()).reason(h.getReason()).build());
    }

    private Vehicle saveVehicle(Vehicle vehicle) {
        try {
            return vehicleRepository.saveAndFlush(vehicle);
        } catch (DataIntegrityViolationException ex) {
            // Only translate the active-plate constraint; other DB failures propagate.
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause.getMessage() != null &&
                        cause.getMessage().toLowerCase(Locale.ROOT).contains("uk_prk_active_plate")) {
                    throw BlueMoonException.conflict("Biển số đã được một phương tiện ACTIVE khác sử dụng");
                }
            }
            throw ex;
        }
    }

    private Vehicle requireVehicleForUpdate(Long vehicleId) {
        validateId(vehicleId, "phương tiện");

        return vehicleRepository.findByIdForUpdate(vehicleId)
                .orElseThrow(() -> BlueMoonException.notFound(
                        "Không tìm thấy phương tiện với ID: " + vehicleId
                ));
    }

    private HouseholdQueryService.UnitInfo requireUnit(Long unitId) {
        validateId(unitId, "căn hộ");

        return householdQueryService.findUnit(unitId)
                .orElseThrow(() -> BlueMoonException.notFound(
                        "Không tìm thấy căn hộ với ID: " + unitId
                ));
    }

    private void saveDetailsHistory(
            Vehicle vehicle,
            LocalDate effectiveOn,
            Long actorId,
            String actorUsername,
            String reason
    ) {
        VehicleDetailsHistory history = VehicleDetailsHistory.builder()
                .vehicleId(vehicle.getId())
                .unitId(vehicle.getUnitId())
                .plateNumber(vehicle.getPlateNumber())
                .vehicleTypeCode(vehicle.getVehicleTypeCode())
                .brand(vehicle.getBrand())
                .color(vehicle.getColor())
                .effectiveOn(effectiveOn)
                .changedBy(actorId)
                .changedByUsername(actorUsername)
                .reason(reason)
                .build();

        detailsHistoryRepository.save(history);
    }

    private void saveStatusHistory(
            Long vehicleId,
            VehicleStatus previousStatus,
            VehicleStatus newStatus,
            LocalDate effectiveOn,
            String reason,
            Long actorId,
            String actorUsername
    ) {
        PrkStatusHistory history = new PrkStatusHistory();
        history.setTargetType(PrkHistoryTarget.VEHICLE);
        history.setTargetId(vehicleId);
        history.setVehicleId(vehicleId);
        history.setPreviousStatus(
                previousStatus == null ? null : previousStatus.name()
        );
        history.setNewStatus(newStatus.name());
        history.setEffectiveOn(effectiveOn);
        history.setReason(reason);
        history.setChangedBy(actorId);
        history.setChangedByUsername(actorUsername);

        statusHistoryRepository.save(history);
    }

    private void writeAudit(
            String action,
            Long vehicleId,
            String details,
            Long actorId,
            String actorUsername,
            String actorRole,
            String clientIp
    ) {
        /*
         * EN: String identifiers are used because the shared constants
         *     do not yet define these PRK actions.
         * VI: Dùng mã chuỗi vì bộ hằng số dùng chung chưa định nghĩa
         *     các hành động PRK này.
         */
        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(action)
                .targetType("VEHICLE")
                .targetId(String.valueOf(vehicleId))
                .details(details)
                .clientIp(clientIp)
                .build());
    }

    private VehicleResponse toResponse(Vehicle vehicle) {
        String unitCode = householdQueryService
                .findUnit(vehicle.getUnitId())
                .map(HouseholdQueryService.UnitInfo::unitCode)
                .orElse(null);

        return toResponse(vehicle, unitCode, null);
    }

    private VehicleResponse toResponse(
            Vehicle vehicle,
            String unitCode,
            String warning
    ) {
        return VehicleResponse.builder()
                .id(vehicle.getId())
                .version(vehicle.getVersion())
                .unitId(vehicle.getUnitId())
                .unitCode(unitCode)
                .plateNumber(vehicle.getPlateNumber())
                .vehicleTypeCode(vehicle.getVehicleTypeCode())
                .brand(vehicle.getBrand())
                .color(vehicle.getColor())
                .status(vehicle.getStatus())
                .createdAt(vehicle.getCreatedAt())
                .updatedAt(vehicle.getUpdatedAt())
                .warning(warning)
                .build();
    }

    private PrkStatusHistoryResponse toHistoryResponse(
            PrkStatusHistory history
    ) {
        return PrkStatusHistoryResponse.builder()
                .id(history.getId())
                .targetType(history.getTargetType())
                .targetId(history.getTargetId())
                .vehicleId(history.getVehicleId())
                .previousStatus(history.getPreviousStatus())
                .newStatus(history.getNewStatus())
                .effectiveOn(history.getEffectiveOn())
                .reason(history.getReason())
                .changedBy(history.getChangedBy())
                .changedByUsername(history.getChangedByUsername())
                .recordedAt(history.getRecordedAt())
                .build();
    }

    private void validateVersion(Long requested, Long stored) {
        if (requested == null || requested < 0) {
            throw BlueMoonException.badRequest(
                    "Phiên bản dữ liệu không hợp lệ"
            );
        }

        if (!Objects.equals(requested, stored)) {
            throw BlueMoonException.conflict(
                    "Dữ liệu phương tiện đã thay đổi. "
                            + "Vui lòng tải lại trước khi cập nhật"
            );
        }
    }

    private void validateId(Long id, String objectName) {
        if (id == null || id <= 0) {
            throw BlueMoonException.badRequest(
                    "ID " + objectName + " không hợp lệ"
            );
        }
    }

    private void validateActor(Long actorId, String actorUsername) {
        if (actorId == null || actorId <= 0
                || actorUsername == null
                || actorUsername.isBlank()
                || actorUsername.length() > 50) {
            throw BlueMoonException.forbidden(
                    "Thông tin người thực hiện không hợp lệ"
            );
        }
    }

    private String normalizeVehicleType(String value) {
        if (value == null || value.isBlank()) {
            throw BlueMoonException.badRequest(
                    "Loại xe không được để trống"
            );
        }

        String normalized = value.trim().toUpperCase(Locale.ROOT);

        if (!VEHICLE_TYPE_CODES.contains(normalized)) {
            throw BlueMoonException.badRequest(
                    "Loại xe chưa được hỗ trợ. "
                            + "Các mã hiện có: MOTORBIKE, CAR"
            );
        }

        return normalized;
    }

    /**
     * EN: Proposed canonical form: uppercase letters/digits,
     *     without whitespace, dots or hyphens.
     *     Example: 59A1-123.45 becomes 59A112345.
     *
     * VI: Dạng chuẩn đề xuất: chữ hoa/chữ số,
     *     bỏ khoảng trắng, dấu chấm và dấu gạch ngang.
     *     Ví dụ: 59A1-123.45 thành 59A112345.
     */
    private String normalizePlate(String value) {
        if (value == null || value.isBlank()) {
            throw BlueMoonException.badRequest(
                    "Biển số xe không được để trống"
            );
        }

        String normalized = value
                .toUpperCase(Locale.ROOT)
                .replaceAll("[\\s.\\-]", "");

        if (normalized.isEmpty()
                || normalized.length() > 20
                || !normalized.matches("[A-Z0-9]+")) {
            throw BlueMoonException.badRequest(
                    "Biển số không hợp lệ: chỉ sử dụng chữ cái, chữ số "
                            + "và các dấu phân cách thông thường"
            );
        }

        return normalized;
    }

    private String optionalText(
            String value,
            int maxLength,
            String fieldName
    ) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String normalized = value.trim();

        if (normalized.length() > maxLength) {
            throw BlueMoonException.badRequest(
                    fieldName + " không được vượt quá "
                            + maxLength + " ký tự"
            );
        }

        return normalized;
    }

    private LocalDate businessToday() {
        return LocalDate.now(BUSINESS_ZONE);
    }

    /**
     * EN: Explicit temporary boundary: only same-day changes.
     *     Reject unsupported dates instead of applying them immediately.
     *
     * VI: Giới hạn tạm thời rõ ràng: chỉ thay đổi trong ngày.
     *     Từ chối ngày chưa hỗ trợ thay vì áp dụng ngay sai thời điểm.
     */
    private void requireToday(LocalDate effectiveOn) {
        if (effectiveOn == null) {
            throw BlueMoonException.badRequest(
                    "Vui lòng nhập ngày hiệu lực"
            );
        }

        if (!effectiveOn.equals(businessToday())) {
            throw BlueMoonException.badRequest(
                    "Phiên bản hiện tại chỉ hỗ trợ ngày hiệu lực hôm nay. "
                            + "Thay đổi hồi tố hoặc trong tương lai chưa được hỗ trợ"
            );
        }
    }
}