package com.bluemoon.common;

import com.bluemoon.aas.repository.AuditLogQueryRepository;
import com.bluemoon.aas.service.AuditLogQueryService;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.FinanceSummaryQueryProvider;
import com.bluemoon.common.integration.FinanceSummaryQueryProvider.FinanceDebtSummary;
import com.bluemoon.common.integration.ParkingSummaryQueryProvider;
import com.bluemoon.common.integration.ParkingSummaryQueryProvider.ParkingVehicleSummary;
import com.bluemoon.common.integration.ResidencySummaryQueryProvider;
import com.bluemoon.common.integration.ResidencySummaryQueryProvider.ResidencySummary;
import com.bluemoon.fin.dto.FeePolicyCreateRequest;
import com.bluemoon.fin.dto.FeePolicyResponse;
import com.bluemoon.fin.dto.PaymentRecordRequest;
import com.bluemoon.fin.dto.PaymentTransactionResponse;
import com.bluemoon.fin.dto.PaymentVoidRequest;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.*;
import com.bluemoon.fin.service.FeePolicyService;
import com.bluemoon.fin.service.PaymentService;
import com.bluemoon.rep.dto.UnifiedSearchResponse;
import com.bluemoon.rep.service.UnifiedSearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Bộ kiểm thử trường hợp biên theo SRS:
 * 1) Input chuẩn & biên trên/dưới (boundary values)
 * 2) Dữ liệu bẩn / sai định dạng / ký tự đặc biệt
 * 3) Lỗi hệ thống / cô lập lỗi từng phần / không ghi AuditLog giả khi DB lỗi
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Boundary, Dirty-Input & System-Fault Unit Tests (FIN, REP, AAS)")
class BoundaryAndFaultUnitTest {

    // =========================================================================
    // 1. FEE POLICY (UC-FIN-002, BR-FIN-001..005)
    // =========================================================================
    @Nested
    @DisplayName("FeePolicyService – Biên giá trị, dữ liệu bẩn & lỗi DB")
    class FeePolicyBoundaryTests {

        @Mock FeePolicyRepository feePolicyRepository;
        @Mock FeeTypeRepository feeTypeRepository;
        @Mock AuditLogger auditLogger;
        @InjectMocks FeePolicyService feePolicyService;

        private FeeType activeFeeType(Long id, String code, FeeCategory category, boolean mandatory) {
            return FeeType.builder().id(id).code(code).name("Fee " + code)
                    .category(category).mandatory(mandatory).active(true).build();
        }

        @Test
        @DisplayName("Biên dưới hợp lệ: unitPrice = 0.00 và effectiveTo == effectiveFrom (hiệu lực đúng 1 ngày)")
        void createPolicy_zeroPriceAndSingleDayEffective_succeeds() {
            FeeType donate = activeFeeType(4L, "DONATE", FeeCategory.DONATION, false);
            when(feeTypeRepository.findById(4L)).thenReturn(Optional.of(donate));
            when(feePolicyRepository.findConflictingPolicies(eq(4L), isNull(), any(), any(), isNull()))
                    .thenReturn(List.of());
            when(feePolicyRepository.save(any(FeePolicy.class))).thenAnswer(inv -> {
                FeePolicy p = inv.getArgument(0);
                p.setId(100L);
                return p;
            });

            FeePolicyCreateRequest req = new FeePolicyCreateRequest();
            req.setFeeTypeId(4L);
            req.setCalculationMethod(CalculationMethod.MANUAL_AMOUNT);
            req.setUnitPrice(new BigDecimal("0.00"));
            req.setBillingCycle(BillingCycle.PER_CAMPAIGN);
            req.setEffectiveFrom(LocalDate.of(2026, 12, 12));
            req.setEffectiveTo(LocalDate.of(2026, 12, 12));
            req.setNote("   "); // dữ liệu bẩn chỉ khoảng trắng -> phải thành null

            FeePolicyResponse res = feePolicyService.createPolicy(req, 1L, "admin", "ADMIN", "127.0.0.1");

            assertThat(res.getId()).isEqualTo(100L);
            assertThat(res.getUnitPrice()).isEqualByComparingTo("0.00");
            assertThat(res.getEffectiveFrom()).isEqualTo(LocalDate.of(2026, 12, 12));
            assertThat(res.getEffectiveTo()).isEqualTo(LocalDate.of(2026, 12, 12));
            assertThat(res.getNote()).isNull();
            verify(auditLogger, times(1)).log(any());
        }

        @Test
        @DisplayName("Vượt biên dưới: unitPrice = -0.01 -> từ chối 400 Bad Request")
        void createPolicy_negativeOneCent_throwsBadRequest() {
            when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(activeFeeType(1L, "SVC", FeeCategory.SERVICE, true)));

            FeePolicyCreateRequest req = new FeePolicyCreateRequest();
            req.setFeeTypeId(1L);
            req.setCalculationMethod(CalculationMethod.PER_AREA);
            req.setUnitPrice(new BigDecimal("-0.01"));
            req.setBillingCycle(BillingCycle.MONTHLY);
            req.setEffectiveFrom(LocalDate.of(2026, 1, 1));

            assertThatThrownBy(() -> feePolicyService.createPolicy(req, 1L, "admin", "ADMIN", "127.0.0.1"))
                    .isInstanceOf(BlueMoonException.class)
                    .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
            verifyNoInteractions(auditLogger);
        }

        @Test
        @DisplayName("Vượt biên số lẻ: unitPrice có 3 chữ số thập phân (1000.123) -> từ chối 400")
        void createPolicy_scaleGreaterThanTwo_throwsBadRequest() {
            when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(activeFeeType(1L, "SVC", FeeCategory.SERVICE, true)));

            FeePolicyCreateRequest req = new FeePolicyCreateRequest();
            req.setFeeTypeId(1L);
            req.setCalculationMethod(CalculationMethod.PER_AREA);
            req.setUnitPrice(new BigDecimal("1000.123"));
            req.setBillingCycle(BillingCycle.MONTHLY);
            req.setEffectiveFrom(LocalDate.of(2026, 1, 1));

            assertThatThrownBy(() -> feePolicyService.createPolicy(req, 1L, "admin", "ADMIN", "127.0.0.1"))
                    .isInstanceOf(BlueMoonException.class)
                    .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        @DisplayName("Ràng buộc nghiệp vụ ngầm: Tạo chính sách trên FeeType đã ngừng sử dụng (active=false) -> 400")
        void createPolicy_inactiveFeeType_throwsBadRequest() {
            FeeType inactive = FeeType.builder().id(9L).code("OLD").name("Phí cũ")
                    .category(FeeCategory.SERVICE).mandatory(true).active(false).build();
            when(feeTypeRepository.findById(9L)).thenReturn(Optional.of(inactive));

            FeePolicyCreateRequest req = new FeePolicyCreateRequest();
            req.setFeeTypeId(9L);
            req.setCalculationMethod(CalculationMethod.PER_AREA);
            req.setUnitPrice(new BigDecimal("5000.00"));
            req.setBillingCycle(BillingCycle.MONTHLY);
            req.setEffectiveFrom(LocalDate.of(2026, 1, 1));

            assertThatThrownBy(() -> feePolicyService.createPolicy(req, 1L, "admin", "ADMIN", "127.0.0.1"))
                    .isInstanceOf(BlueMoonException.class)
                    .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        @DisplayName("Lỗi hệ thống DB: feePolicyRepository.save ném lỗi -> không ghi AuditLog giả")
        void createPolicy_dbFailureOnSave_doesNotWriteAuditLog() {
            FeeType svc = activeFeeType(1L, "SVC", FeeCategory.SERVICE, true);
            when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(svc));
            when(feePolicyRepository.findConflictingPolicies(eq(1L), isNull(), any(), any(), isNull()))
                    .thenReturn(List.of());
            when(feePolicyRepository.save(any())).thenThrow(new DataAccessResourceFailureException("DB down"));

            FeePolicyCreateRequest req = new FeePolicyCreateRequest();
            req.setFeeTypeId(1L);
            req.setCalculationMethod(CalculationMethod.PER_AREA);
            req.setUnitPrice(new BigDecimal("8000.00"));
            req.setBillingCycle(BillingCycle.MONTHLY);
            req.setEffectiveFrom(LocalDate.of(2026, 1, 1));

            assertThatThrownBy(() -> feePolicyService.createPolicy(req, 1L, "admin", "ADMIN", "127.0.0.1"))
                    .isInstanceOf(DataAccessResourceFailureException.class);
            verifyNoInteractions(auditLogger);
        }
    }

    // =========================================================================
    // 2. UNIFIED SEARCH (UC-REP-002, BR-REP-001, BR-REP-003)
    // =========================================================================
    @Nested
    @DisplayName("UnifiedSearchService – Biên độ dài CCCD/UnitCode, dữ liệu bẩn & lỗi phân hệ")
    class UnifiedSearchBoundaryTests {

        @Mock ResidencySummaryQueryProvider residencyProvider;
        @Mock FinanceSummaryQueryProvider financeProvider;
        @Mock ParkingSummaryQueryProvider parkingProvider;
        @InjectMocks UnifiedSearchService unifiedSearchService;

        @BeforeEach
        void init() {
            ReflectionTestUtils.setField(unifiedSearchService, "unitCodeRegex", "^[A-Z]\\d{3,4}$");
        }

        private ResidencySummary sampleUnit(Long householdId) {
            return new ResidencySummary(
                    10L, "A101", "APARTMENT", 1, new BigDecimal("60.00"), true,
                    householdId == null ? "Trống" : "Đang ở",
                    householdId, householdId == null ? null : "HH-A101",
                    householdId == null ? null : "ACTIVE",
                    householdId == null ? null : LocalDate.of(2026, 1, 1),
                    null, null, householdId == null ? 0 : 1, List.of(), null
            );
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   ", "12345678", "1234567890", "12345678901", "1234567890123",
                "A12", "A12345", "1A205", "A1205' OR '1'='1", "%A1205%", "00108800123A"})
        @DisplayName("Biên sai & dữ liệu bẩn (8/10/11/13 số, unitCode 2/5 số, SQLi, rỗng) -> 400 Bad Request")
        void search_invalidBoundariesAndDirtyInputs_throwsBadRequest(String dirtyQuery) {
            assertThatThrownBy(() -> unifiedSearchService.search(dirtyQuery, "ADMIN"))
                    .isInstanceOf(BlueMoonException.class)
                    .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
            verifyNoInteractions(residencyProvider, financeProvider, parkingProvider);
        }

        @Test
        @DisplayName("Biên hợp lệ: CMND 9 chữ số & mã căn hộ 3 chữ số kèm khoảng trắng/chữ thường")
        void search_valid9DigitCmndAnd3DigitUnitCodeWithSpaces_succeeds() {
            when(residencyProvider.findByNationalId("123456789", "ACCOUNTANT"))
                    .thenReturn(Optional.of(sampleUnit(20L)));
            when(financeProvider.getDebtSummary(10L, 20L))
                    .thenReturn(new FinanceDebtSummary(true, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, List.of(), null));

            UnifiedSearchResponse r9 = unifiedSearchService.search("  123456789  ", "ACCOUNTANT");
            assertThat(r9.isFound()).isTrue();
            assertThat(r9.getQueryType()).isEqualTo("NATIONAL_ID");
            assertThat(r9.getQuery()).isEqualTo("****6789");
            assertThat(r9.getParking()).isNull();

            when(residencyProvider.findByUnitCode("A101", "ADMIN")).thenReturn(Optional.of(sampleUnit(null)));
            when(financeProvider.getDebtSummary(10L, null))
                    .thenReturn(new FinanceDebtSummary(true, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, List.of(), null));
            when(parkingProvider.getVehicleSummary(10L))
                    .thenReturn(new ParkingVehicleSummary(true, 0, List.of(), null));

            UnifiedSearchResponse rUnit = unifiedSearchService.search("  a101 ", "ADMIN");
            assertThat(rUnit.isFound()).isTrue();
            assertThat(rUnit.getQuery()).isEqualTo("A101");
            assertThat(rUnit.getResidency().householdId()).isNull();
        }

        @Test
        @DisplayName("Role lạ / null không được rò rỉ dữ liệu FINANCE hay PARKING")
        void search_unknownOrNullRole_restrictsToResidencyOnly() {
            when(residencyProvider.findByUnitCode("A101", "UNKNOWN_ROLE"))
                    .thenReturn(Optional.of(sampleUnit(20L)));

            UnifiedSearchResponse res = unifiedSearchService.search("A101", "UNKNOWN_ROLE");
            assertThat(res.getIncludedSections()).containsExactly("RESIDENCY");
            assertThat(res.getFinance()).isNull();
            assertThat(res.getParking()).isNull();
            verifyNoInteractions(financeProvider, parkingProvider);
        }

        @Test
        @DisplayName("Lỗi hệ thống: HOM lỗi runtime -> trả found=false kèm cảnh báo, không gọi FIN/PRK")
        void search_homDown_returnsGracefulWarningWithout500() {
            when(residencyProvider.findByUnitCode("A101", "ADMIN"))
                    .thenThrow(new RuntimeException("HOM DB timeout"));

            UnifiedSearchResponse res = unifiedSearchService.search("A101", "ADMIN");
            assertThat(res.isFound()).isFalse();
            assertThat(res.getWarnings()).isNotEmpty();
            assertThat(res.getWarnings().get(0)).contains("HOM");
            verifyNoInteractions(financeProvider, parkingProvider);
        }

        @Test
        @DisplayName("Lỗi hệ thống kép: Cả FIN và PRK cùng lỗi -> vẫn trả HOM kèm đủ 2 cảnh báo")
        void search_bothFinAndPrkDown_returnsResidencyAndBothWarnings() {
            when(residencyProvider.findByUnitCode("A101", "ADMIN")).thenReturn(Optional.of(sampleUnit(20L)));
            when(financeProvider.getDebtSummary(10L, 20L)).thenThrow(new RuntimeException("FIN down"));
            when(parkingProvider.getVehicleSummary(10L)).thenThrow(new RuntimeException("PRK down"));

            UnifiedSearchResponse res = unifiedSearchService.search("A101", "ADMIN");
            assertThat(res.isFound()).isTrue();
            assertThat(res.getResidency().unitCode()).isEqualTo("A101");
            assertThat(res.getFinance().dataAvailable()).isFalse();
            assertThat(res.getParking().dataAvailable()).isFalse();
            assertThat(res.getWarnings()).hasSize(2);
            assertThat(res.getWarnings()).anyMatch(w -> w.contains("FIN"));
            assertThat(res.getWarnings()).anyMatch(w -> w.contains("PRK"));
        }
    }

    // =========================================================================
    // 3. PAYMENT SERVICE (UC-FIN-005, UC-FIN-006)
    // =========================================================================
    @Nested
    @DisplayName("PaymentService – Biên thanh toán đúng/vượt 0.01, dữ liệu bẩn & double-void")
    class PaymentBoundaryTests {

        @Mock PaymentTransactionRepository paymentTransactionRepository;
        @Mock HouseholdChargeRepository householdChargeRepository;
        @Mock CollectionPeriodRepository collectionPeriodRepository;
        @Mock FeeTypeRepository feeTypeRepository;
        @Mock AuditLogger auditLogger;
        @InjectMocks PaymentService paymentService;

        private HouseholdCharge charge(BigDecimal due, ChargeStatus status) {
            return HouseholdCharge.builder()
                    .id(50L).collectionPeriodId(10L).feeTypeId(1L)
                    .householdId(101L).householdCode("HH-A1205").unitId(501L).unitCode("A1205")
                    .amountDue(due).amountPaid(BigDecimal.ZERO).overpaidAmount(BigDecimal.ZERO)
                    .status(status).build();
        }

        @Test
        @DisplayName("Biên thanh toán: vừa khớp chính xác amountDue (598500.00) -> PAID, overpaid=0.00")
        void recordPayment_exactAmountDue_setsPaidWithZeroOverpaid() {
            when(householdChargeRepository.findById(50L)).thenReturn(Optional.of(charge(new BigDecimal("598500.00"), ChargeStatus.UNPAID)));
            when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(FeeType.builder().id(1L).code("MGMT").mandatory(true).active(true).build()));
            when(paymentTransactionRepository.save(any())).thenAnswer(inv -> {
                PaymentTransaction tx = inv.getArgument(0);
                tx.setId(10L);
                return tx;
            });
            when(householdChargeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            PaymentRecordRequest req = PaymentRecordRequest.builder()
                    .householdChargeId(50L)
                    .amountReceived(new BigDecimal("598500.00"))
                    .paymentMethod(PaymentMethod.CASH)
                    .build();

            PaymentTransactionResponse res = paymentService.recordPayment(req, 2L, "ketoan", "ACCOUNTANT", "127.0.0.1");
            assertThat(res.getChargeStatus()).isEqualTo(ChargeStatus.PAID);
            assertThat(res.getAmountApplied()).isEqualByComparingTo("598500.00");
            assertThat(res.getOverpaidAmount()).isEqualByComparingTo("0.00");
            assertThat(res.getChargeRemainingAmount()).isEqualByComparingTo("0.00");
        }

        @Test
        @DisplayName("Biên vượt 0.01 đ (598500.01) -> tách đúng overpaidAmount = 0.01")
        void recordPayment_overpaidByOneCent_recordsExactOverpaid() {
            when(householdChargeRepository.findById(50L)).thenReturn(Optional.of(charge(new BigDecimal("598500.00"), ChargeStatus.UNPAID)));
            when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(FeeType.builder().id(1L).code("MGMT").mandatory(true).active(true).build()));
            when(paymentTransactionRepository.save(any())).thenAnswer(inv -> {
                PaymentTransaction tx = inv.getArgument(0);
                tx.setId(11L);
                return tx;
            });
            when(householdChargeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            PaymentRecordRequest req = PaymentRecordRequest.builder()
                    .householdChargeId(50L)
                    .amountReceived(new BigDecimal("598500.01"))
                    .paymentMethod(PaymentMethod.CASH)
                    .build();

            PaymentTransactionResponse res = paymentService.recordPayment(req, 2L, "ketoan", "ACCOUNTANT", "127.0.0.1");
            assertThat(res.getChargeStatus()).isEqualTo(ChargeStatus.PAID);
            assertThat(res.getAmountApplied()).isEqualByComparingTo("598500.00");
            assertThat(res.getOverpaidAmount()).isEqualByComparingTo("0.01");
        }

        @Test
        @DisplayName("Biên sai: Thu tiền vào nghĩa vụ đã CANCELLED -> từ chối 400")
        void recordPayment_cancelledCharge_throwsBadRequest() {
            when(householdChargeRepository.findById(50L)).thenReturn(Optional.of(charge(new BigDecimal("500000.00"), ChargeStatus.CANCELLED)));

            PaymentRecordRequest req = PaymentRecordRequest.builder()
                    .householdChargeId(50L)
                    .amountReceived(new BigDecimal("100000.00"))
                    .paymentMethod(PaymentMethod.CASH)
                    .build();

            assertThatThrownBy(() -> paymentService.recordPayment(req, 2L, "ketoan", "ACCOUNTANT", "127.0.0.1"))
                    .isInstanceOf(BlueMoonException.class)
                    .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        @DisplayName("Dữ liệu bẩn: BANK_TRANSFER với referenceNo chỉ gồm khoảng trắng -> từ chối 400")
        void recordPayment_blankBankReference_throwsBadRequest() {
            when(householdChargeRepository.findById(50L)).thenReturn(Optional.of(charge(new BigDecimal("500000.00"), ChargeStatus.UNPAID)));

            PaymentRecordRequest req = PaymentRecordRequest.builder()
                    .householdChargeId(50L)
                    .amountReceived(new BigDecimal("100000.00"))
                    .paymentMethod(PaymentMethod.BANK_TRANSFER)
                    .referenceNo("    ")
                    .build();

            assertThatThrownBy(() -> paymentService.recordPayment(req, 2L, "ketoan", "ACCOUNTANT", "127.0.0.1"))
                    .isInstanceOf(BlueMoonException.class)
                    .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        @DisplayName("Ràng buộc nghiệp vụ: Double-void giao dịch đã VOIDED -> từ chối 409/400")
        void voidPayment_alreadyVoided_rejected() {
            PaymentTransaction alreadyVoided = PaymentTransaction.builder()
                    .id(1L).householdChargeId(50L).status(PaymentStatus.VOIDED).build();
            when(paymentTransactionRepository.findById(1L)).thenReturn(Optional.of(alreadyVoided));

            assertThatThrownBy(() -> paymentService.voidPayment(
                    1L, new PaymentVoidRequest("Hủy lại lần 2"), 2L, "ketoan", "ACCOUNTANT", "127.0.0.1"))
                    .isInstanceOf(BlueMoonException.class);
            verifyNoInteractions(auditLogger);
        }
    }

    // =========================================================================
    // 4. AUDIT LOG QUERY SERVICE (UC-AAS-004)
    // =========================================================================
    @Nested
    @DisplayName("AuditLogQueryService – Biên ngày & lỗi hệ thống khi xuất Excel")
    class AuditLogBoundaryTests {

        @Mock AuditLogQueryRepository auditLogQueryRepository;
        @Mock AuditLogger auditLogger;
        @InjectMocks AuditLogQueryService auditLogQueryService;

        @Test
        @DisplayName("Biên ngày: fromDate > toDate đúng 1 ngày -> 400 Bad Request")
        void search_fromOneDayAfterTo_throwsBadRequest() {
            assertThatThrownBy(() -> auditLogQueryService.searchAuditLogs(
                    LocalDate.of(2026, 12, 13), LocalDate.of(2026, 12, 12),
                    null, null, null, null, PageRequest.of(0, 20)))
                    .isInstanceOf(BlueMoonException.class)
                    .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        @DisplayName("Lỗi hệ thống DB khi xuất Excel -> không ghi AuditLog AUDIT_LOG_EXPORTED giả")
        void export_dbFailure_doesNotRecordExportAudit() {
            when(auditLogQueryRepository.search(any(), any(), any(), any(), any(), any(), any()))
                    .thenThrow(new DataAccessResourceFailureException("Query timeout"));

            assertThatThrownBy(() -> auditLogQueryService.exportAuditLogsExcel(
                    LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12),
                    null, null, null, null, 1L, "admin", "ADMIN", "127.0.0.1"))
                    .isInstanceOf(DataAccessResourceFailureException.class);
            verifyNoInteractions(auditLogger);
        }
    }
}
