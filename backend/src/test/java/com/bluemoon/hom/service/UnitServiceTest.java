package com.bluemoon.hom.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.crypto.NationalIdCrypto;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.FinanceDebtCheckProvider;
import com.bluemoon.hom.dto.UnitCreateRequest;
import com.bluemoon.hom.dto.UnitResponse;
import com.bluemoon.hom.dto.UnitUpdateRequest;
import com.bluemoon.hom.entity.Unit;
import com.bluemoon.hom.entity.UnitType;
import com.bluemoon.hom.repository.*;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UnitService Unit Tests – UC-HOM-001")
class UnitServiceTest {

    @Mock private UnitRepository unitRepository;
    @Mock private HouseholdRepository householdRepository;
    @Mock private HouseholdHeadAssignmentRepository headAssignmentRepository;
    @Mock private ResidentRepository residentRepository;
    @Mock private UnitPartyRepository unitPartyRepository;
    @Mock private NationalIdCrypto nationalIdCrypto;
    @Mock private FinanceDebtCheckProvider financeDebtCheckProvider;
    @Mock private AuditLogger auditLogger;

    @InjectMocks
    private UnitService unitService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(unitService, "unitCodeRegex", "^[A-Z]\\d{3,4}$");
    }

    @Test
    @DisplayName("Tạo Unit hợp lệ → lưu và ghi Audit UNIT_CREATED")
    void createUnit_success() {
        UnitCreateRequest req = new UnitCreateRequest();
        req.setUnitCode("a1205");
        req.setUnitType(UnitType.APARTMENT);
        req.setFloorNumber(12);
        req.setAreaM2(new BigDecimal("85.50"));

        when(unitRepository.existsByUnitCode("A1205")).thenReturn(false);
        when(unitRepository.save(any(Unit.class))).thenAnswer(inv -> {
            Unit u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });
        when(householdRepository.findByUnitIdAndStatus(eq(1L), any())).thenReturn(Optional.empty());

        UnitResponse res = unitService.createUnit(req, 10L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1");

        assertThat(res.getUnitCode()).isEqualTo("A1205");
        assertThat(res.isOccupied()).isFalse();
        assertThat(res.getOccupancyStatus()).isEqualTo("Trống");
        verify(auditLogger).log(argThat(a -> AuditActionType.UNIT_CREATED.equals(a.getActionType())));
    }

    @Test
    @DisplayName("Mã Unit sai định dạng → ném 400 Bad Request")
    void createUnit_invalidFormat_throwsBadRequest() {
        UnitCreateRequest req = new UnitCreateRequest();
        req.setUnitCode("INVALID-1");
        req.setUnitType(UnitType.APARTMENT);
        req.setFloorNumber(1);
        req.setAreaM2(new BigDecimal("50.00"));

        assertThatThrownBy(() -> unitService.createUnit(req, 10L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Xóa mềm Unit đã phát sinh hộ gia đình → từ chối 409 Conflict")
    void deactivateUnit_withHousehold_throwsConflict() {
        Unit unit = new Unit();
        unit.setId(1L);
        unit.setUnitCode("A1205");
        unit.setActive(true);

        when(unitRepository.findById(1L)).thenReturn(Optional.of(unit));
        when(householdRepository.existsByUnitId(1L)).thenReturn(true);

        assertThatThrownBy(() -> unitService.deactivateUnit(1L, 10L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("Cập nhật diện tích Unit đã có hộ → trả kèm cảnh báo snapshot")
    void updateUnit_areaChangedWithHousehold_returnsWarning() {
        Unit unit = new Unit();
        unit.setId(1L);
        unit.setUnitCode("A1205");
        unit.setUnitType(UnitType.APARTMENT);
        unit.setFloorNumber(12);
        unit.setAreaM2(new BigDecimal("85.50"));
        unit.setActive(true);

        UnitUpdateRequest req = new UnitUpdateRequest();
        req.setUnitType(UnitType.APARTMENT);
        req.setFloorNumber(12);
        req.setAreaM2(new BigDecimal("90.00"));

        when(unitRepository.findById(1L)).thenReturn(Optional.of(unit));
        when(householdRepository.existsByUnitId(1L)).thenReturn(true);
        when(unitRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(householdRepository.findByUnitIdAndStatus(eq(1L), any())).thenReturn(Optional.empty());

        UnitResponse res = unitService.updateUnit(1L, req, 10L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1");

        assertThat(res.getWarning()).contains("snapshot");
    }

    @Test
    @DisplayName("Xóa mềm Unit chưa có hộ nhưng đã phát sinh Charge → từ chối 409 Conflict")
    void deactivateUnit_withCharges_throwsConflict() {
        Unit unit = new Unit();
        unit.setId(2L);
        unit.setUnitCode("A1206");
        unit.setActive(true);

        when(unitRepository.findById(2L)).thenReturn(Optional.of(unit));
        when(householdRepository.existsByUnitId(2L)).thenReturn(false);
        when(financeDebtCheckProvider.hasUnitCharges(2L)).thenReturn(true);

        assertThatThrownBy(() -> unitService.deactivateUnit(2L, 10L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("Cập nhật diện tích Unit đã có Charge → trả kèm cảnh báo snapshot")
    void updateUnit_areaChangedWithCharges_returnsWarning() {
        Unit unit = new Unit();
        unit.setId(2L);
        unit.setUnitCode("A1206");
        unit.setUnitType(UnitType.APARTMENT);
        unit.setFloorNumber(12);
        unit.setAreaM2(new BigDecimal("70.00"));
        unit.setActive(true);

        UnitUpdateRequest req = new UnitUpdateRequest();
        req.setUnitType(UnitType.APARTMENT);
        req.setFloorNumber(12);
        req.setAreaM2(new BigDecimal("75.00"));

        when(unitRepository.findById(2L)).thenReturn(Optional.of(unit));
        when(householdRepository.existsByUnitId(2L)).thenReturn(false);
        when(financeDebtCheckProvider.hasUnitCharges(2L)).thenReturn(true);
        when(unitRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(householdRepository.findByUnitIdAndStatus(eq(2L), any())).thenReturn(Optional.empty());

        UnitResponse res = unitService.updateUnit(2L, req, 10L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1");

        assertThat(res.getWarning()).contains("snapshot");
    }
}
