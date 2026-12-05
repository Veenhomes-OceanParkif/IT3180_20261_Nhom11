package com.bluemoon.rep.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.FinanceSummaryQueryProvider;
import com.bluemoon.common.integration.FinanceSummaryQueryProvider.FinanceDebtSummary;
import com.bluemoon.common.integration.ParkingSummaryQueryProvider;
import com.bluemoon.common.integration.ParkingSummaryQueryProvider.ParkingVehicleSummary;
import com.bluemoon.common.integration.ResidencySummaryQueryProvider;
import com.bluemoon.common.integration.ResidencySummaryQueryProvider.ResidencySummary;
import com.bluemoon.rep.dto.UnifiedSearchResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Unit Tests – UC-REP-002 (UnifiedSearchService, WBS 3.5.1).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – UnifiedSearchService (UC-REP-002)")
class UnifiedSearchServiceTest {

    @Mock ResidencySummaryQueryProvider residencyProvider;
    @Mock FinanceSummaryQueryProvider financeProvider;
    @Mock ParkingSummaryQueryProvider parkingProvider;

    @InjectMocks UnifiedSearchService unifiedSearchService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(unifiedSearchService, "unitCodeRegex", "^[A-Z]\\d{3,4}$");
    }

    private ResidencySummary sampleResidency() {
        return new ResidencySummary(
                10L, "A1205", "APARTMENT", 12, new BigDecimal("85.50"), true, "Đang ở",
                20L, "HH-A1205", "ACTIVE", LocalDate.of(2025, 1, 1),
                30L, "Trần Thị C", 2, List.of(), null
        );
    }

    @Test
    @DisplayName("Chuỗi số không đủ 9 hoặc 12 chữ số → từ chối 400 Bad Request (UC-REP-002 bước 2.1)")
    void search_invalidDigitsLength_throwsBadRequest() {
        assertThatThrownBy(() -> unifiedSearchService.search("01234567", "ADMIN"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Mã căn hộ sai định dạng cấu hình → từ chối 400 Bad Request")
    void search_invalidUnitCode_throwsBadRequest() {
        assertThatThrownBy(() -> unifiedSearchService.search("INVALID-CODE", "ADMIN"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Phân quyền bước 4.2: RESIDENT_MANAGER ẩn Công nợ; ACCOUNTANT ẩn Phương tiện và che CCCD trên query")
    void search_roleScoping_hidesUnauthorizedSections() {
        when(residencyProvider.findByUnitCode("A1205", "RESIDENT_MANAGER"))
                .thenReturn(Optional.of(sampleResidency()));
        when(parkingProvider.getVehicleSummary(10L))
                .thenReturn(new ParkingVehicleSummary(true, 1, List.of(), null));

        UnifiedSearchResponse rmRes = unifiedSearchService.search("a1205", "RESIDENT_MANAGER");
        assertThat(rmRes.isFound()).isTrue();
        assertThat(rmRes.getIncludedSections()).containsExactly("RESIDENCY", "PARKING");
        assertThat(rmRes.getFinance()).isNull();
        assertThat(rmRes.getParking()).isNotNull();
        verifyNoInteractions(financeProvider);

        when(residencyProvider.findByNationalId("001088001234", "ACCOUNTANT"))
                .thenReturn(Optional.of(sampleResidency()));
        when(financeProvider.getDebtSummary(10L, 20L))
                .thenReturn(new FinanceDebtSummary(true, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.TEN, List.of(), null));

        UnifiedSearchResponse accRes = unifiedSearchService.search("001088001234", "ACCOUNTANT");
        assertThat(accRes.isFound()).isTrue();
        assertThat(accRes.getQuery()).isEqualTo("****1234");
        assertThat(accRes.getIncludedSections()).containsExactly("RESIDENCY", "FINANCE");
        assertThat(accRes.getFinance()).isNotNull();
        assertThat(accRes.getParking()).isNull();
        verify(parkingProvider, times(1)).getVehicleSummary(10L); // không gọi thêm lần nào cho ACCOUNTANT
    }

    @Test
    @DisplayName("Cô lập lỗi bước 4.1: Module FIN ném ngoại lệ → vẫn trả Cư trú + Phương tiện kèm cảnh báo")
    void search_financeThrowsException_returnsPartialWithWarning() {
        when(residencyProvider.findByUnitCode("A1205", "ADMIN"))
                .thenReturn(Optional.of(sampleResidency()));
        when(financeProvider.getDebtSummary(10L, 20L))
                .thenThrow(new RuntimeException("Connection timeout"));
        when(parkingProvider.getVehicleSummary(10L))
                .thenReturn(new ParkingVehicleSummary(true, 0, List.of(), null));

        UnifiedSearchResponse res = unifiedSearchService.search("A1205", "ADMIN");
        assertThat(res.isFound()).isTrue();
        assertThat(res.getResidency().unitCode()).isEqualTo("A1205");
        assertThat(res.getFinance().dataAvailable()).isFalse();
        assertThat(res.getWarnings()).anyMatch(w -> w.contains("FIN"));
    }
}
