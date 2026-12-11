package com.bluemoon.fin.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.fin.dto.PaymentRecordRequest;
import com.bluemoon.fin.dto.PaymentTransactionResponse;
import com.bluemoon.fin.dto.PaymentVoidRequest;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.CollectionPeriodRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import com.bluemoon.fin.repository.HouseholdChargeRepository;
import com.bluemoon.fin.repository.PaymentTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * Nghiệp vụ ghi nhận thanh toán (UC-FIN-005) và hủy giao dịch VOIDED (UC-FIN-006).
 * Tuân thủ BR-FIN-001, 010, 011, 012, 013, 014, 018 và FR-FIN-013.
 */
@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final DateTimeFormatter RECEIPT_YEAR_FMT =
            DateTimeFormatter.ofPattern("yyyy").withZone(ZoneOffset.UTC);

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final HouseholdChargeRepository householdChargeRepository;
    private final CollectionPeriodRepository collectionPeriodRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final AuditLogger auditLogger;

    @Transactional
    public PaymentTransactionResponse recordPayment(PaymentRecordRequest req,
                                                    Long actorId, String actorUsername, String actorRole, String clientIp) {
        HouseholdCharge charge = householdChargeRepository.findById(req.getHouseholdChargeId())
                .orElseThrow(() -> BlueMoonException.notFound(
                        "Không tìm thấy nghĩa vụ thu với ID: " + req.getHouseholdChargeId()));

        if (charge.getStatus() == ChargeStatus.CANCELLED) {
            throw BlueMoonException.badRequest("Nghĩa vụ thu đã bị hủy (CANCELLED), không thể ghi nhận thanh toán");
        }

        if (req.getAmountReceived() == null || req.getAmountReceived().compareTo(BigDecimal.ZERO) <= 0) {
            throw BlueMoonException.badRequest("Số tiền thực nhận phải lớn hơn 0");
        }
        BigDecimal amountReceived = req.getAmountReceived().setScale(2, RoundingMode.HALF_UP);

        Instant now = Instant.now();
        Instant paidAt = req.getPaidAt() != null ? req.getPaidAt() : now;
        if (paidAt.isAfter(now.plusSeconds(5))) {
            throw BlueMoonException.badRequest("Thời điểm thu tiền không được ở tương lai");
        }

        String refNo = blankToNull(req.getReferenceNo());
        if (req.getPaymentMethod() == PaymentMethod.BANK_TRANSFER) {
            if (refNo == null) {
                throw BlueMoonException.badRequest("Số tham chiếu giao dịch ngân hàng là bắt buộc với phương thức chuyển khoản (BANK_TRANSFER)");
            }
            if (paymentTransactionRepository.existsByReferenceNoIgnoreCaseAndStatus(refNo, PaymentStatus.POSTED)) {
                throw BlueMoonException.conflict("Số tham chiếu ngân hàng '" + refNo + "' đã tồn tại ở một giao dịch khác");
            }
        } else if (refNo != null && paymentTransactionRepository.existsByReferenceNoIgnoreCaseAndStatus(refNo, PaymentStatus.POSTED)) {
            throw BlueMoonException.conflict("Số tham chiếu '" + refNo + "' đã tồn tại ở một giao dịch khác");
        }

        // LC4: Đóng góp tự nguyện (mức phải thu khởi tạo = 0) -> cập nhật amountDue bằng số hộ đóng góp
        FeeType feeType = feeTypeRepository.findById(charge.getFeeTypeId()).orElse(null);
        if (feeType != null && !feeType.isMandatory() && charge.getAmountDue().compareTo(BigDecimal.ZERO) == 0) {
            charge.setAmountDue(amountReceived);
        }

        BigDecimal remaining = charge.getRemainingAmount();
        if (remaining.compareTo(BigDecimal.ZERO) == 0 && !req.isConfirmOverpayment()) {
            throw BlueMoonException.badRequest(
                    "Nghĩa vụ thu đã ở trạng thái PAID (còn nợ = 0). Khoản tiền nhận vào sẽ được tách hoàn toàn thành phần chênh lệch (overpaid). "
                            + "Vui lòng xác nhận (confirmOverpayment = true) trước khi lưu.");
        }

        BigDecimal amountApplied = amountReceived.min(remaining);
        BigDecimal overpaidAmount = amountReceived.subtract(amountApplied);

        String receiptCode = generateReceiptCode(paidAt);
        PaymentTransaction tx = PaymentTransaction.builder()
                .householdChargeId(charge.getId())
                .receiptCode(receiptCode)
                .amountReceived(amountReceived)
                .amountApplied(amountApplied)
                .overpaidAmount(overpaidAmount)
                .paymentMethod(req.getPaymentMethod())
                .paidAt(paidAt)
                .payerName(blankToNull(req.getPayerName()))
                .referenceNo(refNo)
                .note(blankToNull(req.getNote()))
                .status(PaymentStatus.POSTED)
                .createdBy(actorUsername)
                .build();

        PaymentTransaction savedTx = paymentTransactionRepository.save(tx);

        // Cập nhật nguyên tử trên charge (khóa lạc quan @Version, BR-FIN-013)
        charge.setAmountPaid(charge.getAmountPaid().add(amountApplied));
        charge.setOverpaidAmount(charge.getOverpaidAmount().add(overpaidAmount));
        updateChargeStatus(charge);
        HouseholdCharge updatedCharge = householdChargeRepository.save(charge);

        String auditDetails = String.format(
                "Ghi nhận thanh toán %s: hộ=%s (%s), thực nhận=%s, áp dụng=%s, vượt=%s, phương thức=%s%s, trạng thái=%s",
                savedTx.getReceiptCode(),
                updatedCharge.getHouseholdCode(),
                updatedCharge.getUnitCode(),
                savedTx.getAmountReceived().toPlainString(),
                savedTx.getAmountApplied().toPlainString(),
                savedTx.getOverpaidAmount().toPlainString(),
                savedTx.getPaymentMethod(),
                refNo != null ? ", ref=" + refNo : "",
                updatedCharge.getStatus());

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.PAYMENT_RECORDED)
                .targetType(AuditTargetType.PAYMENT_TRANSACTION)
                .targetId(String.valueOf(savedTx.getId()))
                .details(auditDetails)
                .clientIp(clientIp)
                .build());

        String notice = overpaidAmount.compareTo(BigDecimal.ZERO) > 0
                ? "Phát sinh khoản thanh toán vượt " + overpaidAmount.toPlainString()
                + " đồng; khoản chênh lệch đã được ghi nhận riêng (BR-FIN-012)."
                : null;

        return toResponse(savedTx, updatedCharge, notice);
    }

    @Transactional
    public PaymentTransactionResponse voidPayment(Long paymentId, PaymentVoidRequest req,
                                                  Long actorId, String actorUsername, String actorRole, String clientIp) {
        PaymentTransaction tx = paymentTransactionRepository.findById(paymentId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy giao dịch thanh toán với ID: " + paymentId));

        if (tx.getStatus() == PaymentStatus.VOIDED) {
            throw BlueMoonException.badRequest("Giao dịch thanh toán '" + tx.getReceiptCode() + "' đã bị hủy (VOIDED) trước đó");
        }

        HouseholdCharge charge = householdChargeRepository.findById(tx.getHouseholdChargeId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nghĩa vụ thu liên quan"));

        // UC-FIN-006 bước 4: kiểm tra charge không bị đóng băng bởi kỳ đã chốt (CLOSED)
        CollectionPeriod period = collectionPeriodRepository.findById(charge.getCollectionPeriodId()).orElse(null);
        if (period != null && period.getStatus() == CollectionPeriodStatus.CLOSED) {
            throw BlueMoonException.badRequest(
                    "Kỳ thu '" + period.getCode() + "' đã chốt (CLOSED), không thể hủy giao dịch thanh toán thuộc kỳ này");
        }

        tx.setStatus(PaymentStatus.VOIDED);
        tx.setVoidReason(req.getReason().trim());
        tx.setVoidedBy(actorUsername);
        tx.setVoidedAt(Instant.now());
        PaymentTransaction savedTx = paymentTransactionRepository.save(tx);

        // Tính lại amount_paid và overpaid_amount từ các giao dịch POSTED còn lại (BR-FIN-010)
        BigDecimal recalculatedPaid = paymentTransactionRepository.sumAppliedByChargeIdAndStatus(
                charge.getId(), PaymentStatus.POSTED);
        BigDecimal recalculatedOverpaid = paymentTransactionRepository.sumOverpaidByChargeIdAndStatus(
                charge.getId(), PaymentStatus.POSTED);

        charge.setAmountPaid(recalculatedPaid != null ? recalculatedPaid : BigDecimal.ZERO);
        charge.setOverpaidAmount(recalculatedOverpaid != null ? recalculatedOverpaid : BigDecimal.ZERO);
        updateChargeStatus(charge);
        HouseholdCharge updatedCharge = householdChargeRepository.save(charge);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.PAYMENT_VOIDED)
                .targetType(AuditTargetType.PAYMENT_TRANSACTION)
                .targetId(String.valueOf(savedTx.getId()))
                .details(String.format("Hủy giao dịch %s (VOIDED): thực nhận=%s, áp dụng=%s, lý do=%s, trạng thái charge mới=%s",
                        savedTx.getReceiptCode(),
                        savedTx.getAmountReceived().toPlainString(),
                        savedTx.getAmountApplied().toPlainString(),
                        savedTx.getVoidReason(),
                        updatedCharge.getStatus()))
                .clientIp(clientIp)
                .build());

        return toResponse(savedTx, updatedCharge, null);
    }

    @Transactional(readOnly = true)
    public Page<PaymentTransactionResponse> searchPayments(Long chargeId,
                                                           PaymentStatus status,
                                                           String keyword,
                                                           Pageable pageable) {
        return paymentTransactionRepository.search(chargeId, status, blankToNull(keyword), pageable)
                .map(tx -> toResponse(tx, null, null));
    }

    @Transactional(readOnly = true)
    public List<PaymentTransactionResponse> getPaymentsByCharge(Long chargeId) {
        return paymentTransactionRepository.findByHouseholdChargeIdOrderByPaidAtDescIdDesc(chargeId)
                .stream()
                .map(tx -> toResponse(tx, null, null))
                .toList();
    }

    private void updateChargeStatus(HouseholdCharge charge) {
        if (charge.getAmountPaid().compareTo(BigDecimal.ZERO) <= 0) {
            charge.setStatus(ChargeStatus.UNPAID);
        } else if (charge.getAmountPaid().compareTo(charge.getAmountDue()) < 0) {
            charge.setStatus(ChargeStatus.PARTIAL);
        } else {
            charge.setStatus(ChargeStatus.PAID);
        }
    }

    private String generateReceiptCode(Instant paidAt) {
        String year = RECEIPT_YEAR_FMT.format(paidAt);
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "PT-" + year + "-" + suffix;
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    public PaymentTransactionResponse toResponse(PaymentTransaction tx, HouseholdCharge charge, String notice) {
        return PaymentTransactionResponse.builder()
                .id(tx.getId())
                .householdChargeId(tx.getHouseholdChargeId())
                .receiptCode(tx.getReceiptCode())
                .amountReceived(tx.getAmountReceived())
                .amountApplied(tx.getAmountApplied())
                .overpaidAmount(tx.getOverpaidAmount())
                .paymentMethod(tx.getPaymentMethod())
                .paidAt(tx.getPaidAt())
                .payerName(tx.getPayerName())
                .referenceNo(tx.getReferenceNo())
                .note(tx.getNote())
                .status(tx.getStatus())
                .voidReason(tx.getVoidReason())
                .voidedBy(tx.getVoidedBy())
                .voidedAt(tx.getVoidedAt())
                .createdBy(tx.getCreatedBy())
                .createdAt(tx.getCreatedAt())
                .chargeAmountDue(charge != null ? charge.getAmountDue() : null)
                .chargeAmountPaid(charge != null ? charge.getAmountPaid() : null)
                .chargeRemainingAmount(charge != null ? charge.getRemainingAmount() : null)
                .chargeOverpaidTotal(charge != null ? charge.getOverpaidAmount() : null)
                .chargeStatus(charge != null ? charge.getStatus() : null)
                .notice(notice)
                .build();
    }
}
