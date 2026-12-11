package com.bluemoon.fin.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.fin.dto.CollectionPeriodCreateRequest;
import com.bluemoon.fin.dto.CollectionPeriodResponse;
import com.bluemoon.fin.entity.CollectionPeriod;
import com.bluemoon.fin.entity.CollectionPeriodStatus;
import com.bluemoon.fin.entity.FeeType;
import com.bluemoon.fin.repository.CollectionPeriodRepository;
import com.bluemoon.fin.repository.FeePolicyRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Nghiệp vụ quản lý Kỳ thu / Đợt đóng góp (CollectionPeriod) – UC-FIN-003 (WBS 3.2.3).
 */
@Service
@RequiredArgsConstructor
public class CollectionPeriodService {

    private final CollectionPeriodRepository collectionPeriodRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final FeePolicyRepository feePolicyRepository;
    private final AuditLogger auditLogger;

    @Transactional
    public CollectionPeriodResponse createPeriod(CollectionPeriodCreateRequest req,
                                                 Long actorId, String actorUsername, String actorRole, String clientIp) {
        String code = req.getCode().trim();
        if (collectionPeriodRepository.existsByCodeIgnoreCase(code)) {
            throw BlueMoonException.conflict("Mã kỳ thu '" + code + "' đã tồn tại");
        }

        validateDates(req.getStartDate(), req.getEndDate(), req.getDueDate());

        FeeType feeType = feeTypeRepository.findById(req.getFeeTypeId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy loại khoản thu với ID: " + req.getFeeTypeId()));
        if (!feeType.isActive()) {
            throw BlueMoonException.badRequest("Loại khoản thu '" + feeType.getCode() + "' đã ngừng sử dụng");
        }

        if (collectionPeriodRepository.existsOverlappingPeriod(feeType.getId(), req.getStartDate(), req.getEndDate())) {
            throw BlueMoonException.conflict("Đã tồn tại kỳ thu khác của loại khoản thu '" + feeType.getCode()
                    + "' trùng khoảng thời gian " + req.getStartDate() + " đến " + req.getEndDate());
        }

        if (feeType.isMandatory()) {
            if (!feePolicyRepository.existsEffectivePolicyOn(feeType.getId(), req.getStartDate())) {
                throw BlueMoonException.badRequest(
                        "Chưa có chính sách tính phí (FeePolicy) hiệu lực tại ngày " + req.getStartDate()
                                + " cho khoản thu bắt buộc '" + feeType.getCode()
                                + "'. Vui lòng yêu cầu ADMIN cấu hình chính sách trước.");
            }
        }

        BigDecimal defaultAmount = req.getDefaultAmount();
        if (!feeType.isMandatory() && defaultAmount == null) {
            defaultAmount = BigDecimal.ZERO;
        }

        CollectionPeriodStatus initialStatus = req.isOpenImmediately()
                ? CollectionPeriodStatus.OPEN
                : CollectionPeriodStatus.DRAFT;

        CollectionPeriod period = CollectionPeriod.builder()
                .feeTypeId(feeType.getId())
                .code(code)
                .name(req.getName().trim())
                .startDate(req.getStartDate())
                .endDate(req.getEndDate())
                .dueDate(req.getDueDate())
                .status(initialStatus)
                .defaultAmount(defaultAmount)
                .description(blankToNull(req.getDescription()))
                .createdBy(actorUsername)
                .build();

        CollectionPeriod saved = collectionPeriodRepository.save(period);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.COLLECTION_PERIOD_CREATED)
                .targetType(AuditTargetType.COLLECTION_PERIOD)
                .targetId(String.valueOf(saved.getId()))
                .details(String.format("Tạo kỳ thu %s (%s) cho %s [%s..%s, hạn %s], trạng thái=%s",
                        saved.getCode(), saved.getName(), feeType.getCode(),
                        saved.getStartDate(), saved.getEndDate(), saved.getDueDate(), saved.getStatus()))
                .clientIp(clientIp)
                .build());

        return toResponse(saved, feeType);
    }

    @Transactional
    public CollectionPeriodResponse openPeriod(Long id,
                                               Long actorId, String actorUsername, String actorRole, String clientIp) {
        CollectionPeriod period = findOrThrow(id);
        if (period.getStatus() == CollectionPeriodStatus.CLOSED) {
            throw BlueMoonException.badRequest("Kỳ thu '" + period.getCode() + "' đã đóng (CLOSED), không thể mở lại");
        }
        if (period.getStatus() == CollectionPeriodStatus.OPEN) {
            throw BlueMoonException.badRequest("Kỳ thu '" + period.getCode() + "' đang ở trạng thái OPEN");
        }

        FeeType feeType = feeTypeRepository.findById(period.getFeeTypeId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy loại khoản thu"));

        if (feeType.isMandatory() && !feePolicyRepository.existsEffectivePolicyOn(feeType.getId(), period.getStartDate())) {
            throw BlueMoonException.badRequest(
                    "Không có chính sách tính phí hiệu lực tại ngày " + period.getStartDate()
                            + " cho '" + feeType.getCode() + "'. Vui lòng yêu cầu ADMIN cấu hình trước khi mở kỳ.");
        }

        period.setStatus(CollectionPeriodStatus.OPEN);
        CollectionPeriod saved = collectionPeriodRepository.save(period);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.COLLECTION_PERIOD_OPENED)
                .targetType(AuditTargetType.COLLECTION_PERIOD)
                .targetId(String.valueOf(saved.getId()))
                .details("Mở kỳ thu " + saved.getCode() + " (OPEN)")
                .clientIp(clientIp)
                .build());

        return toResponse(saved, feeType);
    }

    @Transactional
    public CollectionPeriodResponse closePeriod(Long id,
                                                Long actorId, String actorUsername, String actorRole, String clientIp) {
        CollectionPeriod period = findOrThrow(id);
        if (period.getStatus() == CollectionPeriodStatus.CLOSED) {
            throw BlueMoonException.badRequest("Kỳ thu '" + period.getCode() + "' đã ở trạng thái CLOSED");
        }

        FeeType feeType = feeTypeRepository.findById(period.getFeeTypeId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy loại khoản thu"));

        period.setStatus(CollectionPeriodStatus.CLOSED);
        CollectionPeriod saved = collectionPeriodRepository.save(period);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.COLLECTION_PERIOD_CLOSED)
                .targetType(AuditTargetType.COLLECTION_PERIOD)
                .targetId(String.valueOf(saved.getId()))
                .details("Đóng kỳ thu " + saved.getCode() + " (CLOSED)")
                .clientIp(clientIp)
                .build());

        return toResponse(saved, feeType);
    }

    @Transactional(readOnly = true)
    public Page<CollectionPeriodResponse> searchPeriods(Long feeTypeId,
                                                        CollectionPeriodStatus status,
                                                        String keyword,
                                                        Pageable pageable) {
        String kw = blankToNull(keyword);
        Page<CollectionPeriod> page = collectionPeriodRepository.search(feeTypeId, status, kw, pageable);
        Map<Long, FeeType> feeTypeMap = feeTypeRepository.findAll().stream()
                .collect(Collectors.toMap(FeeType::getId, ft -> ft));
        return page.map(cp -> toResponse(cp, feeTypeMap.get(cp.getFeeTypeId())));
    }

    @Transactional(readOnly = true)
    public CollectionPeriodResponse getPeriod(Long id) {
        CollectionPeriod period = findOrThrow(id);
        FeeType feeType = feeTypeRepository.findById(period.getFeeTypeId()).orElse(null);
        return toResponse(period, feeType);
    }

    private CollectionPeriod findOrThrow(Long id) {
        return collectionPeriodRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy kỳ thu với ID: " + id));
    }

    private void validateDates(LocalDate startDate, LocalDate endDate, LocalDate dueDate) {
        if (endDate.isBefore(startDate)) {
            throw BlueMoonException.badRequest("Ngày kết thúc không được trước ngày bắt đầu");
        }
        if (dueDate.isBefore(startDate)) {
            throw BlueMoonException.badRequest("Hạn nộp không được trước ngày bắt đầu kỳ thu");
        }
    }

    private String blankToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    private CollectionPeriodResponse toResponse(CollectionPeriod cp, FeeType feeType) {
        return CollectionPeriodResponse.builder()
                .id(cp.getId())
                .feeTypeId(cp.getFeeTypeId())
                .feeTypeCode(feeType != null ? feeType.getCode() : null)
                .feeTypeName(feeType != null ? feeType.getName() : null)
                .mandatory(feeType != null && feeType.isMandatory())
                .code(cp.getCode())
                .name(cp.getName())
                .startDate(cp.getStartDate())
                .endDate(cp.getEndDate())
                .dueDate(cp.getDueDate())
                .status(cp.getStatus())
                .defaultAmount(cp.getDefaultAmount())
                .description(cp.getDescription())
                .createdBy(cp.getCreatedBy())
                .createdAt(cp.getCreatedAt())
                .updatedAt(cp.getUpdatedAt())
                .build();
    }
}
