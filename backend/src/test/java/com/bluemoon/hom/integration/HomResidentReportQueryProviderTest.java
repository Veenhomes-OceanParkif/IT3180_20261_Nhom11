package com.bluemoon.hom.integration;

import com.bluemoon.common.crypto.NationalIdCrypto;
import com.bluemoon.common.integration.ResidentReportQueryProvider.MonthlyResidencySnapshot;
import com.bluemoon.hom.entity.*;
import com.bluemoon.hom.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – HomResidentReportQueryProvider (WBS 3.5.2, BR-REP-001)")
class HomResidentReportQueryProviderTest {

    @Mock private UnitRepository unitRepository;
    @Mock private HouseholdRepository householdRepository;
    @Mock private HouseholdMembershipRepository membershipRepository;
    @Mock private HouseholdHeadAssignmentRepository headAssignmentRepository;
    @Mock private ResidentRepository residentRepository;
    @Mock private TemporaryResidenceRepository tempResidenceRepository;
    @Mock private TemporaryAbsenceRepository tempAbsenceRepository;
    @Mock private ResidentHistoryRepository residentHistoryRepository;
    @Mock private NationalIdCrypto nationalIdCrypto;

    private HomResidentReportQueryProvider provider;

    @BeforeEach
    void setUp() {
        provider = new HomResidentReportQueryProvider(
                unitRepository, householdRepository, membershipRepository,
                headAssignmentRepository, residentRepository,
                tempResidenceRepository, tempAbsenceRepository,
                residentHistoryRepository, nationalIdCrypto);
    }

    @Test
    @DisplayName("Tái dựng chính xác hộ đang ở, nhân khẩu tạm trú và biến động tại kỳ tháng quá khứ (10/2026)")
    void queryMonthlySnapshot_reconstructsHistoricalMonthAccurately() {
        YearMonth oct2026 = YearMonth.of(2026, 10);

        Unit u1 = new Unit(); u1.setId(1L); u1.setUnitCode("A1001"); u1.setFloorNumber(10); u1.setActive(true);
        Unit u2 = new Unit(); u2.setId(2L); u2.setUnitCode("A1002"); u2.setFloorNumber(10); u2.setActive(true);
        Unit uInactive = new Unit(); uInactive.setId(3L); uInactive.setUnitCode("A1099"); uInactive.setFloorNumber(10); uInactive.setActive(false);

        // Hộ 1 bắt đầu 10/2026 và kết thúc vào tháng 11/2026 -> tại cuối tháng 10 vẫn đang ở
        Household hhEndedLater = new Household();
        hhEndedLater.setId(10L); hhEndedLater.setUnitId(1L); hhEndedLater.setHouseholdCode("HH-A1001");
        hhEndedLater.setStatus(HouseholdStatus.ENDED);
        hhEndedLater.setStartedOn(LocalDate.of(2026, 10, 5));
        hhEndedLater.setEndedOn(LocalDate.of(2026, 11, 15));

        // Hộ 2 mới lập tháng 11/2026 -> KHÔNG được tính trong tháng 10
        Household hhFuture = new Household();
        hhFuture.setId(11L); hhFuture.setUnitId(2L); hhFuture.setHouseholdCode("HH-A1002");
        hhFuture.setStatus(HouseholdStatus.ACTIVE);
        hhFuture.setStartedOn(LocalDate.of(2026, 11, 1));

        Resident rHead = new Resident();
        rHead.setId(100L); rHead.setFullName("Nguyễn Văn Đầu");
        rHead.setDateOfBirth(LocalDate.of(1988, 3, 12)); rHead.setGender(Gender.MALE);
        rHead.setNationalIdEnc(new byte[]{1, 2, 3}); rHead.setNationalIdLast4("5678");
        rHead.setLifecycleStatus(ResidentLifecycleStatus.MOVED_OUT); // chuyển đi tháng 11

        HouseholdMembership mHead = new HouseholdMembership();
        mHead.setId(200L); mHead.setHouseholdId(10L); mHead.setResidentId(100L);
        mHead.setRelationshipToHead("Chủ hộ");
        mHead.setResidenceType(ResidenceType.PERMANENT_RESIDENCE);
        mHead.setJoinedOn(LocalDate.of(2026, 10, 5));
        mHead.setLeftOn(LocalDate.of(2026, 11, 15));

        HouseholdHeadAssignment ha = new HouseholdHeadAssignment();
        ha.setId(300L); ha.setHouseholdId(10L); ha.setResidentId(100L);
        ha.setFromDate(LocalDate.of(2026, 10, 5)); ha.setToDate(LocalDate.of(2026, 11, 15));

        // Có đợt tạm trú bao trùm ngày 31/10/2026 -> tháng 10 phải ghi nhận TEMPORARY_RESIDENCE
        TemporaryResidence tr = new TemporaryResidence();
        tr.setId(400L); tr.setMembershipId(200L);
        tr.setStartDate(LocalDate.of(2026, 10, 6));
        tr.setEndDate(LocalDate.of(2026, 11, 10));

        ResidentHistory hist = new ResidentHistory();
        hist.setId(500L); hist.setResidentId(100L); hist.setHouseholdId(10L);
        hist.setEventType("HOUSEHOLD_CREATED");
        hist.setOccurredOn(LocalDate.of(2026, 10, 5));
        hist.setRecordedBy("quanly1");

        when(unitRepository.findAll()).thenReturn(List.of(u1, u2, uInactive));
        when(householdRepository.findAll()).thenReturn(List.of(hhEndedLater, hhFuture));
        when(headAssignmentRepository.findAll()).thenReturn(List.of(ha));
        when(residentRepository.findAll()).thenReturn(List.of(rHead));
        when(membershipRepository.findAll()).thenReturn(List.of(mHead));
        when(tempResidenceRepository.findAll()).thenReturn(List.of(tr));
        when(tempAbsenceRepository.findAll()).thenReturn(List.of());
        when(residentHistoryRepository.findAllInPeriod(oct2026.atDay(1), oct2026.atEndOfMonth()))
                .thenReturn(List.of(hist));
        when(nationalIdCrypto.decrypt(new byte[]{1, 2, 3})).thenReturn("001088005678");

        MonthlyResidencySnapshot snap = provider.queryMonthlySnapshot(oct2026);

        assertThat(snap.dataAvailable()).isTrue();
        assertThat(snap.totalActiveUnits()).isEqualTo(2);
        assertThat(snap.occupiedUnits()).isEqualTo(1);
        assertThat(snap.vacantUnits()).isEqualTo(1);
        assertThat(snap.totalActiveHouseholds()).isEqualTo(1);
        assertThat(snap.newHouseholdsInMonth()).isEqualTo(1);
        assertThat(snap.endedHouseholdsInMonth()).isZero();
        assertThat(snap.activeResidents()).hasSize(1);
        assertThat(snap.activeResidents().get(0).head()).isTrue();
        assertThat(snap.activeResidents().get(0).residenceType()).isEqualTo("TEMPORARY_RESIDENCE");
        assertThat(snap.activeResidents().get(0).fullNationalId()).isEqualTo("001088005678");
        assertThat(snap.activeResidents().get(0).maskedNationalId()).isEqualTo("****5678");
        assertThat(snap.monthlyChanges()).hasSize(1);
        assertThat(snap.monthlyChanges().get(0).eventType()).isEqualTo("HOUSEHOLD_CREATED");
    }
}
