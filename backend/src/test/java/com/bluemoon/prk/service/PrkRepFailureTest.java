package com.bluemoon.prk.service;

import com.bluemoon.common.integration.FinanceSummaryQueryProvider;
import com.bluemoon.common.integration.FinanceSummaryQueryProvider.FinanceDebtSummary;
import com.bluemoon.common.integration.ResidencySummaryQueryProvider;
import com.bluemoon.common.integration.ResidencySummaryQueryProvider.ResidencySummary;
import com.bluemoon.prk.repository.ParkingSummaryRepository;
import com.bluemoon.rep.service.UnifiedSearchService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PrkRepFailureTest {

    @Test
    void unavailablePrkDoesNotMasqueradeAsEmpty() {
        ParkingSummaryRepository repository = mock(ParkingSummaryRepository.class);
        var provider = new ParkingSummaryQueryProviderImpl(repository);
        var hom = mock(ResidencySummaryQueryProvider.class);
        var fin = mock(FinanceSummaryQueryProvider.class);
        var service = new UnifiedSearchService(hom, fin, provider);
        ReflectionTestUtils.setField(service, "unitCodeRegex", "^[A-Z]\\d{3,4}$");

        when(hom.findByUnitCode("A1205", "ADMIN"))
                .thenReturn(Optional.of(new ResidencySummary(
                        10L, "A1205", "APARTMENT", 12, new BigDecimal("85.50"), true, "Đang ở",
                        20L, "HH-A1205", "ACTIVE", LocalDate.of(2025, 1, 1),
                        30L, "Test Resident", 1, List.of(), null)));
        when(fin.getDebtSummary(10L, 20L))
                .thenReturn(new FinanceDebtSummary(true, BigDecimal.TEN, BigDecimal.ZERO,
                        BigDecimal.TEN, List.of(), null));
        when(repository.findCurrentVehicles(eq(10L), any(), any(), any(), any()))
                .thenThrow(new IllegalStateException("PRK unavailable"));

        var result = service.search("A1205", "ADMIN");
        assertThat(result.isFound()).isTrue();
        assertThat(result.getResidency().unitCode()).isEqualTo("A1205");
        assertThat(result.getFinance().dataAvailable()).isTrue();
        assertThat(result.getParking().dataAvailable()).isFalse();
        assertThat(result.getParking().vehicles()).isEmpty();
        assertThat(result.getWarnings()).anyMatch(w -> w.contains("PRK"));
    }

    @Test
    void ambiguousRowsFailRatherThanReturningDuplicateVehicles() {
        ParkingSummaryRepository repository = mock(ParkingSummaryRepository.class);
        var provider = new ParkingSummaryQueryProviderImpl(repository);
        var row = mock(ParkingSummaryRepository.SummaryRow.class);
        when(row.getVehicleId()).thenReturn(1L);
        when(row.getRegistrationStatus()).thenReturn(com.bluemoon.prk.entity.RegistrationStatus.APPROVED);
        when(repository.findCurrentVehicles(eq(10L), any(), any(), any(), any()))
                .thenReturn(List.of(row, row));
        assertThatThrownBy(() -> provider.getVehicleSummary(10L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Multiple current PRK rows");
    }
}
