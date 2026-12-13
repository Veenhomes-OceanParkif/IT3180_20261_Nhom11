package com.bluemoon.fin.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.fin.dto.ChargeStatementResponse;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.ChargeItemRepository;
import com.bluemoon.fin.repository.CollectionPeriodRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import com.bluemoon.fin.repository.HouseholdChargeRepository;
import com.bluemoon.fin.service.ChargeStatementService.ExportFile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – ChargeStatementService (UC-FIN-008)")
class ChargeStatementServiceTest {

    @Mock HouseholdChargeRepository householdChargeRepository;
    @Mock CollectionPeriodRepository collectionPeriodRepository;
    @Mock FeeTypeRepository feeTypeRepository;
    @Mock ChargeItemRepository chargeItemRepository;
    @Mock AuditLogger auditLogger;

    @InjectMocks ChargeStatementService service;

    private CollectionPeriod period() {
        return CollectionPeriod.builder().id(10L).feeTypeId(1L).code("2026-11").name("Phí quản lý tháng 11/2026")
                .startDate(LocalDate.of(2026, 11, 1)).endDate(LocalDate.of(2026, 11, 30))
                .dueDate(LocalDate.of(2026, 12, 10)).status(CollectionPeriodStatus.OPEN).build();
    }

    private FeeType feeType() {
        return FeeType.builder().id(1L).code("MGMT").name("Phí quản lý chung cư").mandatory(true).active(true).build();
    }

    private HouseholdCharge charge(long id, long householdId, String unit, String paid) {
        return HouseholdCharge.builder().id(id).collectionPeriodId(10L).feeTypeId(1L)
                .householdId(householdId).householdCode("HH-" + unit).unitId(500 + householdId).unitCode(unit)
                .calculationMethod(CalculationMethod.PER_AREA)
                .unitPriceSnapshot(new BigDecimal("7000.00")).areaM2Snapshot(new BigDecimal("85.50"))
                .amountDue(new BigDecimal("598500.00")).amountPaid(new BigDecimal(paid))
                .overpaidAmount(BigDecimal.ZERO).status(ChargeStatus.UNPAID).build();
    }

    private void stubBasics(List<HouseholdCharge> charges) {
        when(collectionPeriodRepository.findById(10L)).thenReturn(Optional.of(period()));
        when(householdChargeRepository.findByCollectionPeriodIdAndStatusNot(10L, ChargeStatus.CANCELLED)).thenReturn(charges);
        lenient().when(feeTypeRepository.findAllById(any())).thenReturn(List.of(feeType()));
    }

    @Test
    @DisplayName("Chính: tổng hợp theo hộ, công thức diện tích × đơn giá lấy từ snapshot, sắp theo mã căn hộ")
    void buildStatement_allHouseholds() {
        stubBasics(List.of(charge(2, 102, "B0101", "0"), charge(1, 101, "A1205", "400000")));

        ChargeStatementResponse res = service.buildStatement(10L, null);

        assertThat(res.getHouseholdCount()).isEqualTo(2);
        assertThat(res.getStatements().get(0).getUnitCode()).isEqualTo("A1205");
        assertThat(res.getStatements().get(0).getLines().get(0).getFormula()).isEqualTo("85,50 m² × 7.000 = 598.500");
        assertThat(res.getStatements().get(0).getTotalRemaining()).isEqualByComparingTo("198500");
        assertThat(res.getTotalAmountDue()).isEqualByComparingTo("1197000");
        assertThat(res.getTotalAmountPaid()).isEqualByComparingTo("400000");
        assertThat(res.getSkippedHouseholds()).isEmpty();
    }

    @Test
    @DisplayName("4.1: Hộ được chọn nhưng không có charge trong kỳ → bỏ qua và liệt kê")
    void buildStatement_skipsHouseholdWithoutCharge() {
        stubBasics(List.of(charge(1, 101, "A1205", "0")));

        ChargeStatementResponse res = service.buildStatement(10L, List.of(101L, 999L));

        assertThat(res.getHouseholdCount()).isEqualTo(1);
        assertThat(res.getSkippedHouseholds()).containsExactly("Hộ ID 999");
    }

    @Test
    @DisplayName("2.1: Kỳ chưa sinh nghĩa vụ → báo cần sinh trước (UC-FIN-004)")
    void buildStatement_periodWithoutCharges_rejected() {
        stubBasics(List.of());

        assertThatThrownBy(() -> service.buildStatement(10L, null))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("UC-FIN-004");
    }

    @Test
    @DisplayName("Phạm vi chọn không trùng hộ nào → từ chối")
    void buildStatement_noHouseholdInScope_rejected() {
        stubBasics(List.of(charge(1, 101, "A1205", "0")));

        assertThatThrownBy(() -> service.buildStatement(10L, List.of(999L)))
                .isInstanceOf(BlueMoonException.class);
    }

    @Test
    @DisplayName("Kỳ không tồn tại → 404")
    void buildStatement_unknownPeriod() {
        when(collectionPeriodRepository.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buildStatement(77L, null)).isInstanceOf(BlueMoonException.class);
    }

    @Test
    @DisplayName("Xuất PDF thông báo: file hợp lệ và ghi Audit FIN_STATEMENT_EXPORTED")
    void export_pdf_writesAudit() {
        stubBasics(List.of(charge(1, 101, "A1205", "0"), charge(2, 102, "B0101", "0")));

        ExportFile f = service.export(10L, null, ChargeStatementService.Format.PDF, ChargeStatementService.Mode.NOTICE,
                3L, "ketoan01", "ACCOUNTANT", "127.0.0.1");

        assertThat(new String(f.content(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(f.filename()).isEqualTo("thong-bao-thu-phi-2026-11.pdf");
        assertThat(f.contentType()).isEqualTo("application/pdf");

        ArgumentCaptor<AuditLogRequest> cap = ArgumentCaptor.forClass(AuditLogRequest.class);
        verify(auditLogger).log(cap.capture());
        assertThat(cap.getValue().getActionType()).isEqualTo(AuditActionType.FIN_STATEMENT_EXPORTED);
        assertThat(cap.getValue().getActorUsername()).isEqualTo("ketoan01");
    }

    @Test
    @DisplayName("Xuất Excel: file .xlsx (zip) và ghi Audit")
    void export_excel_writesAudit() {
        stubBasics(List.of(charge(1, 101, "A1205", "0")));

        ExportFile f = service.export(10L, null, ChargeStatementService.Format.EXCEL, ChargeStatementService.Mode.SUMMARY,
                3L, "ketoan01", "ACCOUNTANT", "127.0.0.1");

        assertThat(f.content()[0]).isEqualTo((byte) 'P');   // zip: "PK"
        assertThat(f.content()[1]).isEqualTo((byte) 'K');
        assertThat(f.filename()).endsWith(".xlsx");
        verify(auditLogger).log(any(AuditLogRequest.class));
    }

    @Test
    @DisplayName("Định dạng số tiền: ngăn nghìn bằng dấu chấm, bỏ .00")
    void money_format() {
        assertThat(ChargeStatementService.money(new BigDecimal("598500.00"))).isEqualTo("598.500");
        assertThat(ChargeStatementService.money(new BigDecimal("71820000"))).isEqualTo("71.820.000");
        assertThat(ChargeStatementService.money(new BigDecimal("1000.50"))).isEqualTo("1.000,50");
        assertThat(ChargeStatementService.decimal2(new BigDecimal("85.5"))).isEqualTo("85,50");
    }

    @Test
    @DisplayName("Phí gửi xe: bảng kê kèm chi tiết từng biển số; PDF và Excel xuất được")
    void parkingCharge_listsPlates() {
        HouseholdCharge parking = HouseholdCharge.builder().id(3L).collectionPeriodId(10L).feeTypeId(1L)
                .householdId(101L).householdCode("HH-A1205").unitId(501L).unitCode("A1205")
                .calculationMethod(CalculationMethod.PER_VEHICLE)
                .unitPriceSnapshot(new BigDecimal("70000.00")).quantitySnapshot(new BigDecimal("2"))
                .amountDue(new BigDecimal("140000.00")).amountPaid(BigDecimal.ZERO).overpaidAmount(BigDecimal.ZERO)
                .status(ChargeStatus.UNPAID).build();
        stubBasics(List.of(parking));
        when(chargeItemRepository.findByChargeIdInOrderByChargeIdAscPlateNumberAsc(any())).thenReturn(List.of(
                ChargeItem.builder().chargeId(3L).plateNumber("30H-999.99").vehicleTypeCode("CAR")
                        .unitPriceSnapshot(new BigDecimal("70000")).amount(new BigDecimal("70000")).build(),
                ChargeItem.builder().chargeId(3L).plateNumber("59A1-123.45").vehicleTypeCode("MOTORBIKE")
                        .unitPriceSnapshot(new BigDecimal("70000")).amount(new BigDecimal("70000")).build()));

        ChargeStatementResponse res = service.buildStatement(10L, null);

        ChargeStatementResponse.Line line = res.getStatements().get(0).getLines().get(0);
        assertThat(line.getFormula()).isEqualTo("2 xe × 70.000 = 140.000");
        assertThat(line.getItems()).extracting(ChargeStatementResponse.VehicleItem::getPlateNumber)
                .containsExactly("30H-999.99", "59A1-123.45");
        assertThat(service.renderPdf(res, ChargeStatementService.Mode.NOTICE).length).isGreaterThan(1000);
        assertThat(service.renderExcel(res).length).isGreaterThan(100);
    }
}
