package com.bluemoon.fin.service;

import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.fin.dto.CollectionPeriodCreateRequest;
import com.bluemoon.fin.dto.CollectionPeriodResponse;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.CollectionPeriodRepository;
import com.bluemoon.fin.repository.FeePolicyRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – CollectionPeriodService (UC-FIN-003) & FeeType OPEN-period guard (UC-FIN-001)")
class CollectionPeriodServiceTest {

    @Mock CollectionPeriodRepository collectionPeriodRepository;
    @Mock FeeTypeRepository feeTypeRepository;
    @Mock FeePolicyRepository feePolicyRepository;
    @Mock AuditLogger auditLogger;

    @InjectMocks CollectionPeriodService collectionPeriodService;
    @InjectMocks FeeTypeService feeTypeService;

    private FeeType mandatoryMgmtFee() {
        return FeeType.builder()
                .id(1L).code("MGMT").name("Phí quản lý").category(FeeCategory.MANAGEMENT)
                .mandatory(true).active(true).build();
    }

    private FeeType voluntaryDonationFee() {
        return FeeType.builder()
                .id(2L).code("DON_TET").name("Ủng hộ Tết").category(FeeCategory.DONATION)
                .mandatory(false).active(true).build();
    }

    @Test
    @DisplayName("UC-FIN-003: Tạo kỳ thu bắt buộc thành công khi có FeePolicy hiệu lực")
    void createMandatoryPeriod_success() {
        when(collectionPeriodRepository.existsByCodeIgnoreCase("MGMT-2026-11")).thenReturn(false);
        when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(mandatoryMgmtFee()));
        when(collectionPeriodRepository.existsOverlappingPeriod(eq(1L), any(), any())).thenReturn(false);
        when(feePolicyRepository.existsEffectivePolicyOn(1L, LocalDate.of(2026, 11, 1))).thenReturn(true);
        when(collectionPeriodRepository.save(any())).thenAnswer(inv -> {
            CollectionPeriod p = inv.getArgument(0);
            p.setId(10L);
            return p;
        });

        CollectionPeriodCreateRequest req = CollectionPeriodCreateRequest.builder()
                .feeTypeId(1L)
                .code("MGMT-2026-11")
                .name("Phí quản lý tháng 11/2026")
                .startDate(LocalDate.of(2026, 11, 1))
                .endDate(LocalDate.of(2026, 11, 30))
                .dueDate(LocalDate.of(2026, 12, 10))
                .openImmediately(true)
                .build();

        CollectionPeriodResponse res = collectionPeriodService.createPeriod(req, 2L, "acc1", "ACCOUNTANT", "127.0.0.1");

        assertThat(res.getId()).isEqualTo(10L);
        assertThat(res.getStatus()).isEqualTo(CollectionPeriodStatus.OPEN);
        verify(auditLogger).log(any());
    }

    @Test
    @DisplayName("UC-FIN-003 4.1: Chặn tạo kỳ thu bắt buộc khi chưa có FeePolicy hiệu lực")
    void createMandatoryPeriod_noPolicy_rejected() {
        when(collectionPeriodRepository.existsByCodeIgnoreCase("MGMT-2026-12")).thenReturn(false);
        when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(mandatoryMgmtFee()));
        when(collectionPeriodRepository.existsOverlappingPeriod(eq(1L), any(), any())).thenReturn(false);
        when(feePolicyRepository.existsEffectivePolicyOn(1L, LocalDate.of(2026, 12, 1))).thenReturn(false);

        CollectionPeriodCreateRequest req = CollectionPeriodCreateRequest.builder()
                .feeTypeId(1L)
                .code("MGMT-2026-12")
                .name("Phí quản lý tháng 12/2026")
                .startDate(LocalDate.of(2026, 12, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .dueDate(LocalDate.of(2027, 1, 10))
                .build();

        assertThatThrownBy(() -> collectionPeriodService.createPeriod(req, 2L, "acc1", "ACCOUNTANT", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("ADMIN");
    }

    @Test
    @DisplayName("UC-FIN-003 LC2: Đợt đóng góp tự nguyện không cần FeePolicy và mặc định defaultAmount = 0")
    void createDonationPeriod_defaultsToZero() {
        when(collectionPeriodRepository.existsByCodeIgnoreCase("DON-2026-TET")).thenReturn(false);
        when(feeTypeRepository.findById(2L)).thenReturn(Optional.of(voluntaryDonationFee()));
        when(collectionPeriodRepository.existsOverlappingPeriod(eq(2L), any(), any())).thenReturn(false);
        when(collectionPeriodRepository.save(any())).thenAnswer(inv -> {
            CollectionPeriod p = inv.getArgument(0);
            p.setId(20L);
            return p;
        });

        CollectionPeriodCreateRequest req = CollectionPeriodCreateRequest.builder()
                .feeTypeId(2L)
                .code("DON-2026-TET")
                .name("Ủng hộ Tết 2026")
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 1, 31))
                .dueDate(LocalDate.of(2026, 1, 31))
                .build();

        CollectionPeriodResponse res = collectionPeriodService.createPeriod(req, 2L, "acc1", "ACCOUNTANT", "127.0.0.1");

        assertThat(res.getDefaultAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(res.getStatus()).isEqualTo(CollectionPeriodStatus.DRAFT);
    }

    @Test
    @DisplayName("UC-FIN-003 3.2: Chặn tạo kỳ thu trùng khoảng thời gian cùng loại khoản thu")
    void createPeriod_overlapping_rejected() {
        when(collectionPeriodRepository.existsByCodeIgnoreCase("MGMT-DUP")).thenReturn(false);
        when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(mandatoryMgmtFee()));
        when(collectionPeriodRepository.existsOverlappingPeriod(eq(1L), any(), any())).thenReturn(true);

        CollectionPeriodCreateRequest req = CollectionPeriodCreateRequest.builder()
                .feeTypeId(1L).code("MGMT-DUP").name("Trùng kỳ")
                .startDate(LocalDate.of(2026, 11, 10))
                .endDate(LocalDate.of(2026, 11, 20))
                .dueDate(LocalDate.of(2026, 12, 1))
                .build();

        assertThatThrownBy(() -> collectionPeriodService.createPeriod(req, 2L, "acc1", "ACCOUNTANT", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("trùng khoảng thời gian");
    }

    @Test
    @DisplayName("UC-FIN-001 sub-flow: Chặn ngừng sử dụng FeeType đang có kỳ thu OPEN")
    void deactivateFeeType_withOpenPeriod_blocked() {
        when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(mandatoryMgmtFee()));
        when(collectionPeriodRepository.existsByFeeTypeIdAndStatus(1L, CollectionPeriodStatus.OPEN)).thenReturn(true);

        assertThatThrownBy(() -> feeTypeService.deactivateFeeType(1L, 2L, "acc1", "ACCOUNTANT", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("OPEN");
    }
}
