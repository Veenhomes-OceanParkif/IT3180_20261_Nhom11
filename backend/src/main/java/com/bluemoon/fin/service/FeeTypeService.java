package com.bluemoon.fin.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.fin.dto.FeeTypeCreateRequest;
import com.bluemoon.fin.dto.FeeTypeResponse;
import com.bluemoon.fin.dto.FeeTypeUpdateRequest;
import com.bluemoon.fin.entity.CollectionPeriodStatus;
import com.bluemoon.fin.entity.FeeCategory;
import com.bluemoon.fin.entity.FeeType;
import com.bluemoon.fin.repository.CollectionPeriodRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Nghiệp vụ danh mục Loại khoản thu – UC-FIN-001, BR-FIN-008, BR-FIN-009.
 */
@Service
@RequiredArgsConstructor
public class FeeTypeService {

    private final FeeTypeRepository feeTypeRepository;
    private final CollectionPeriodRepository collectionPeriodRepository;
    private final AuditLogger auditLogger;

    @Transactional(readOnly = true)
    public List<FeeTypeResponse> listFeeTypes(boolean includeInactive, FeeCategory category, String keyword) {
        String kw = (keyword == null || keyword.isBlank()) ? null : "%" + keyword.trim().toLowerCase() + "%";
        return feeTypeRepository.search(includeInactive, category, kw)
                .stream()
                .map(ft -> FeeTypeResponse.from(ft, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public FeeTypeResponse getFeeType(Long id) {
        FeeType ft = findOrThrow(id);
        return FeeTypeResponse.from(ft, null);
    }

    @Transactional
    public FeeTypeResponse createFeeType(FeeTypeCreateRequest req,
                                         Long actorId, String actorUsername, String actorRole, String clientIp) {
        String code = req.getCode().trim().toUpperCase();
        if (feeTypeRepository.existsByCode(code)) {
            throw BlueMoonException.conflict("Mã khoản thu '" + code + "' đã tồn tại");
        }
        if (req.getCategory() == FeeCategory.DONATION && Boolean.TRUE.equals(req.getMandatory())) {
            throw BlueMoonException.badRequest("Khoản thu nhóm DONATION bắt buộc phải có tính chất tự nguyện (mandatory = false)");
        }

        FeeType ft = FeeType.builder()
                .code(code)
                .name(req.getName().trim())
                .category(req.getCategory())
                .mandatory(Boolean.TRUE.equals(req.getMandatory()))
                .active(true)
                .description(blankToNull(req.getDescription()))
                .build();
        FeeType saved = feeTypeRepository.save(ft);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.FEE_TYPE_CREATED)
                .targetType(AuditTargetType.FEE_TYPE)
                .targetId(String.valueOf(saved.getId()))
                .details("Tạo loại khoản thu " + saved.getCode() + " (" + saved.getName() + "), nhóm " + saved.getCategory())
                .clientIp(clientIp)
                .build());

        String notice = saved.isMandatory()
                ? "Lưu ý: ADMIN cần cấu hình Chính sách tính phí (Fee Policy) hiệu lực trước khi sinh nghĩa vụ thu."
                : null;
        return FeeTypeResponse.from(saved, notice);
    }

    @Transactional
    public FeeTypeResponse updateFeeType(Long id, FeeTypeUpdateRequest req,
                                         Long actorId, String actorUsername, String actorRole, String clientIp) {
        FeeType ft = findOrThrow(id);
        ft.setName(req.getName().trim());
        if (req.getDescription() != null) {
            ft.setDescription(blankToNull(req.getDescription()));
        }
        FeeType saved = feeTypeRepository.save(ft);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.FEE_TYPE_UPDATED)
                .targetType(AuditTargetType.FEE_TYPE)
                .targetId(String.valueOf(saved.getId()))
                .details("Cập nhật loại khoản thu " + saved.getCode() + ": " + saved.getName())
                .clientIp(clientIp)
                .build());

        return FeeTypeResponse.from(saved, null);
    }

    @Transactional
    public FeeTypeResponse deactivateFeeType(Long id,
                                             Long actorId, String actorUsername, String actorRole, String clientIp) {
        FeeType ft = findOrThrow(id);
        if (!ft.isActive()) {
            throw BlueMoonException.badRequest("Loại khoản thu đã ở trạng thái ngừng sử dụng");
        }
        if (collectionPeriodRepository.existsByFeeTypeIdAndStatus(id, CollectionPeriodStatus.OPEN)) {
            throw BlueMoonException.conflict(
                    "Không thể ngừng sử dụng loại khoản thu '" + ft.getCode() + "' vì đang có kỳ thu ở trạng thái OPEN");
        }
        ft.setActive(false);
        FeeType saved = feeTypeRepository.save(ft);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.FEE_TYPE_DEACTIVATED)
                .targetType(AuditTargetType.FEE_TYPE)
                .targetId(String.valueOf(saved.getId()))
                .details("Ngừng sử dụng loại khoản thu " + saved.getCode())
                .clientIp(clientIp)
                .build());

        return FeeTypeResponse.from(saved, null);
    }

    public FeeType findOrThrow(Long id) {
        return feeTypeRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy loại khoản thu với ID: " + id));
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
