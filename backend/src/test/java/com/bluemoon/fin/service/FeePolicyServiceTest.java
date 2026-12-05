package com.bluemoon.fin.service;

import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.fin.dto.FeePolicyCreateRequest;
import com.bluemoon.fin.dto.FeeTypeCreateRequest;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.FeePolicyRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * Unit Tests – UC-FIN-002 (FeePolicyService) & UC-FIN-001 (FeeTypeService).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – FeePolicyService & FeeTypeService")
class FeePolicyServiceTest {

    @Mock FeePolicyRepository feePolicyRepository;
    @Mock FeeTypeRepository feeTypeRepository;
    @Mock AuditLogger auditLogger;

    @InjectMocks FeePolicyService feePolicyService;
    @InjectMocks FeeTypeService feeTypeService;

    @Test
    @DisplayName("Khoản thu DONATION đặt mandatory = true → từ chối 400 Bad Request")
    void createFeeType_donationMandatory_throwsBadRequest() {
        FeeTypeCreateRequest req = new FeeTypeCreateRequest();
        req.setCode("TET2027");
        req.setName("Đóng góp Tết");
        req.setCategory(FeeCategory.DONATION);
        req.setMandatory(true);

        when(feeTypeRepository.existsByCode("TET2027")).thenReturn(false);

        assertThatThrownBy(() -> feeTypeService.createFeeType(req, 1L, "ketoan1", "ACCOUNTANT", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Phương thức PER_VEHICLE áp vào khoản thu nhóm SERVICE → từ chối 400 (UC-FIN-002 4.3)")
    void createPolicy_perVehicleOnServiceFee_throwsBadRequest() {
        FeeType svc = FeeType.builder().id(1L).code("SVC").name("Phí dịch vụ")
                .category(FeeCategory.SERVICE).mandatory(true).active(true).build();
        when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(svc));

        FeePolicyCreateRequest req = new FeePolicyCreateRequest();
        req.setFeeTypeId(1L);
        req.setCalculationMethod(CalculationMethod.PER_VEHICLE);
        req.setUnitPrice(new BigDecimal("70000.00"));
        req.setBillingCycle(BillingCycle.MONTHLY);
        req.setEffectiveFrom(LocalDate.of(2026, 1, 1));

        assertThatThrownBy(() -> feePolicyService.createPolicy(req, 1L, "admin", "ADMIN", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Ngày kết thúc hiệu lực trước ngày bắt đầu → từ chối 400")
    void createPolicy_endBeforeStart_throwsBadRequest() {
        FeeType mgmt = FeeType.builder().id(2L).code("MGMT").name("Phí quản lý")
                .category(FeeCategory.MANAGEMENT).mandatory(true).active(true).build();
        when(feeTypeRepository.findById(2L)).thenReturn(Optional.of(mgmt));

        FeePolicyCreateRequest req = new FeePolicyCreateRequest();
        req.setFeeTypeId(2L);
        req.setCalculationMethod(CalculationMethod.PER_AREA);
        req.setUnitPrice(new BigDecimal("7000.00"));
        req.setBillingCycle(BillingCycle.MONTHLY);
        req.setEffectiveFrom(LocalDate.of(2026, 6, 1));
        req.setEffectiveTo(LocalDate.of(2026, 5, 1));

        assertThatThrownBy(() -> feePolicyService.createPolicy(req, 1L, "admin", "ADMIN", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Chồng lấn hiệu lực cùng loại khoản thu và loại Unit → từ chối 409 kèm mã chính sách xung đột (BR-FIN-004)")
    void createPolicy_overlappingDates_throwsConflictWithExistingId() {
        FeeType mgmt = FeeType.builder().id(2L).code("MGMT").name("Phí quản lý")
                .category(FeeCategory.MANAGEMENT).mandatory(true).active(true).build();
        when(feeTypeRepository.findById(2L)).thenReturn(Optional.of(mgmt));

        FeePolicy existing = FeePolicy.builder()
                .id(99L)
                .feeTypeId(2L)
                .calculationMethod(CalculationMethod.PER_AREA)
                .unitPrice(new BigDecimal("6500.00"))
                .billingCycle(BillingCycle.MONTHLY)
                .unitType(ApplicableUnitType.APARTMENT)
                .effectiveFrom(LocalDate.of(2026, 1, 1))
                .effectiveTo(null)
                .build();

        when(feePolicyRepository.findConflictingPolicies(
                eq(2L), eq(ApplicableUnitType.APARTMENT), any(LocalDate.class), any(LocalDate.class), isNull()))
                .thenReturn(List.of(existing));

        FeePolicyCreateRequest req = new FeePolicyCreateRequest();
        req.setFeeTypeId(2L);
        req.setCalculationMethod(CalculationMethod.PER_AREA);
        req.setUnitPrice(new BigDecimal("7000.00"));
        req.setBillingCycle(BillingCycle.MONTHLY);
        req.setUnitType(ApplicableUnitType.APARTMENT);
        req.setEffectiveFrom(LocalDate.of(2026, 7, 1));

        assertThatThrownBy(() -> feePolicyService.createPolicy(req, 1L, "admin", "ADMIN", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("#99")
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);
    }
}
