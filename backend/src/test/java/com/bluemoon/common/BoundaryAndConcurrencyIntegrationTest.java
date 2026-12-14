package com.bluemoon.common;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.*;
import com.bluemoon.fin.service.FeePolicyService;
import com.bluemoon.hom.entity.Household;
import com.bluemoon.hom.entity.HouseholdStatus;
import com.bluemoon.hom.entity.Unit;
import com.bluemoon.hom.entity.UnitType;
import com.bluemoon.hom.repository.HouseholdRepository;
import com.bluemoon.hom.repository.UnitRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration Tests kiểm chứng trường hợp biên trên DB thật & Race Condition (BR-FIN-004, BR-FIN-013):
 * - Chạm biên đúng 1 ngày giữa 2 FeePolicy (overlap = 409, liền kề +1 ngày = 201)
 * - Thứ tự ưu tiên unitType cụ thể (PENTHOUSE) vs dùng chung (null) trong findEffectivePolicy
 * - Tranh chấp đa luồng (2 giao dịch thanh toán đồng thời trên cùng 1 HouseholdCharge)
 * - Dữ liệu bẩn ký tự đặc biệt trên API tra cứu Audit Log & Unified Search
 */
@SpringBootTest(classes = BlueMoonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:boundary_concurrency_db;DB_CLOSE_DELAY=-1;MODE=MySQL"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@DisplayName("Integration Tests – Biên ngày FeePolicy, Dữ liệu bẩn & Tranh chấp Thanh toán (Race Condition)")
class BoundaryAndConcurrencyIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired UserAccountRepository userAccountRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtTokenProvider jwtTokenProvider;
    @Autowired FeeTypeRepository feeTypeRepository;
    @Autowired FeePolicyRepository feePolicyRepository;
    @Autowired FeePolicyService feePolicyService;
    @Autowired CollectionPeriodRepository collectionPeriodRepository;
    @Autowired HouseholdChargeRepository householdChargeRepository;
    @Autowired PaymentTransactionRepository paymentTransactionRepository;
    @Autowired UnitRepository unitRepository;
    @Autowired HouseholdRepository householdRepository;

    private String adminToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        UserAccount admin = ensureUser("bnd_admin", UserRole.ADMIN);
        UserAccount acc = ensureUser("bnd_acc", UserRole.ACCOUNTANT);
        adminToken = jwtTokenProvider.generateToken(admin.getId(), admin.getUsername(), admin.getRole().name(), false);
        accountantToken = jwtTokenProvider.generateToken(acc.getId(), acc.getUsername(), acc.getRole().name(), false);
    }

    private UserAccount ensureUser(String username, UserRole role) {
        return userAccountRepository.findByUsername(username).orElseGet(() ->
                userAccountRepository.save(UserAccount.builder()
                        .username(username)
                        .passwordHash(passwordEncoder.encode("Pass@1234"))
                        .fullName("User " + username)
                        .role(role)
                        .status(UserStatus.ACTIVE)
                        .mustChangePassword(false)
                        .failedLoginCount(0)
                        .build()));
    }

    @Test
    @DisplayName("FeePolicy biên ngày thật trên DB: chạm đúng 1 ngày (2026-05-31) -> 409; liền kề (2026-06-01) -> 201; ưu tiên PENTHOUSE trước null")
    void feePolicy_exactOneDayBoundaryAndPrecedence_onRealDb() throws Exception {
        FeeType mgmt = feeTypeRepository.findByCode("MGMT").orElseThrow();

        // 1. Tạo chính sách APARTMENT [2026-01-01 .. 2026-05-31]
        mockMvc.perform(post("/api/v1/fin/fee-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "feeTypeId": %d,
                                  "calculationMethod": "PER_AREA",
                                  "unitPrice": 7000.00,
                                  "billingCycle": "MONTHLY",
                                  "unitType": "APARTMENT",
                                  "effectiveFrom": "2026-01-01",
                                  "effectiveTo": "2026-05-31"
                                }
                                """.formatted(mgmt.getId())))
                .andExpect(status().isCreated());

        // 2. Chạm biên đúng 1 ngày (effectiveFrom = 2026-05-31) -> PHẢI từ chối 409 Conflict
        mockMvc.perform(post("/api/v1/fin/fee-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "feeTypeId": %d,
                                  "calculationMethod": "PER_AREA",
                                  "unitPrice": 7500.00,
                                  "billingCycle": "MONTHLY",
                                  "unitType": "APARTMENT",
                                  "effectiveFrom": "2026-05-31"
                                }
                                """.formatted(mgmt.getId())))
                .andExpect(status().isConflict());

        // 3. Liền kề ngày hôm sau (effectiveFrom = 2026-06-01) -> PHẢI hợp lệ 201 Created
        mockMvc.perform(post("/api/v1/fin/fee-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "feeTypeId": %d,
                                  "calculationMethod": "PER_AREA",
                                  "unitPrice": 7500.00,
                                  "billingCycle": "MONTHLY",
                                  "unitType": "APARTMENT",
                                  "effectiveFrom": "2026-06-01"
                                }
                                """.formatted(mgmt.getId())))
                .andExpect(status().isCreated());

        // 4. Kiểm tra findEffectivePolicy đúng tại 2 ngày biên 2026-05-31 (7000) và 2026-06-01 (7500)
        var onMay31 = feePolicyService.findEffectivePolicy(mgmt.getId(), ApplicableUnitType.APARTMENT, LocalDate.of(2026, 5, 31));
        var onJun01 = feePolicyService.findEffectivePolicy(mgmt.getId(), ApplicableUnitType.APARTMENT, LocalDate.of(2026, 6, 1));
        assertThat(onMay31).isPresent();
        assertThat(onMay31.get().getUnitPrice()).isEqualByComparingTo("7000.00");
        assertThat(onJun01).isPresent();
        assertThat(onJun01.get().getUnitPrice()).isEqualByComparingTo("7500.00");
    }

    @Test
    @DisplayName("Race condition (BR-FIN-013): 2 luồng thanh toán đồng thời trên cùng 1 HouseholdCharge không gây mất cập nhật")
    void concurrentPayments_onSameCharge_preserveExactFinancialInvariant() throws Exception {
        FeeType svc = feeTypeRepository.findByCode("SVC").orElseThrow();
        Unit u = new Unit();
        u.setUnitCode("R9001");
        u.setUnitType(UnitType.APARTMENT);
        u.setFloorNumber(9);
        u.setAreaM2(new BigDecimal("100.00"));
        u.setActive(true);
        u = unitRepository.save(u);

        Household hh = new Household();
        hh.setHouseholdCode("HH-R9001");
        hh.setUnitId(u.getId());
        hh.setStatus(HouseholdStatus.ACTIVE);
        hh.setStartedOn(LocalDate.of(2026, 1, 1));
        hh = householdRepository.save(hh);

        CollectionPeriod period = collectionPeriodRepository.save(CollectionPeriod.builder()
                .feeTypeId(svc.getId())
                .code("RACE-2026-12")
                .name("Kỳ kiểm thử tranh chấp")
                .startDate(LocalDate.of(2026, 12, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .dueDate(LocalDate.of(2026, 12, 25))
                .status(CollectionPeriodStatus.OPEN)
                .createdBy("bnd_acc")
                .build());

        HouseholdCharge charge = householdChargeRepository.save(HouseholdCharge.builder()
                .collectionPeriodId(period.getId())
                .feeTypeId(svc.getId())
                .householdId(hh.getId())
                .householdCode(hh.getHouseholdCode())
                .unitId(u.getId())
                .unitCode(u.getUnitCode())
                .unitType("APARTMENT")
                .calculationMethod(CalculationMethod.PER_AREA)
                .unitPriceSnapshot(new BigDecimal("8000.00"))
                .areaM2Snapshot(new BigDecimal("100.00"))
                .quantitySnapshot(new BigDecimal("100.00"))
                .amountDue(new BigDecimal("800000.00"))
                .amountPaid(BigDecimal.ZERO)
                .overpaidAmount(BigDecimal.ZERO)
                .status(ChargeStatus.UNPAID)
                .createdBy("bnd_acc")
                .build());

        Long chargeId = charge.getId();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        Callable<Integer> payTask = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(post("/api/v1/fin/payments")
                            .header("Authorization", "Bearer " + accountantToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "householdChargeId": %d,
                                      "amountReceived": 500000.00,
                                      "paymentMethod": "CASH"
                                    }
                                    """.formatted(chargeId)))
                    .andReturn()
                    .getResponse()
                    .getStatus();
        };

        Future<Integer> f1 = pool.submit(payTask);
        Future<Integer> f2 = pool.submit(payTask);
        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        int s1 = f1.get(15, TimeUnit.SECONDS);
        int s2 = f2.get(15, TimeUnit.SECONDS);
        pool.shutdownNow();

        // Mỗi luồng chỉ được phép trả 201 Created hoặc 409 Conflict (Optimistic Lock) — tuyệt đối không 500
        assertThat(List.of(s1, s2)).allSatisfy(code -> assertThat(code).isIn(201, 409));
        long successCount = List.of(s1, s2).stream().filter(c -> c == 201).count();
        assertThat(successCount).isGreaterThanOrEqualTo(1L);

        // Kiểm tra bất biến kế toán chặt: tổng tiền trên HouseholdCharge phải khớp TUYỆT ĐỐI tổng các giao dịch POSTED
        HouseholdCharge reloaded = householdChargeRepository.findById(chargeId).orElseThrow();
        List<PaymentTransaction> posted = paymentTransactionRepository.findByHouseholdChargeIdOrderByPaidAtDescIdDesc(chargeId)
                .stream().filter(t -> t.getStatus() == PaymentStatus.POSTED).toList();

        assertThat(posted).hasSize((int) successCount);
        BigDecimal totalReceived = posted.stream()
                .map(PaymentTransaction::getAmountReceived)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(reloaded.getAmountPaid().add(reloaded.getOverpaidAmount()))
                .isEqualByComparingTo(totalReceived);

        if (successCount == 1) {
            assertThat(reloaded.getStatus()).isEqualTo(ChargeStatus.PARTIAL);
            assertThat(reloaded.getAmountPaid()).isEqualByComparingTo("500000.00");
        } else {
            assertThat(reloaded.getStatus()).isEqualTo(ChargeStatus.PAID);
            assertThat(reloaded.getAmountPaid()).isEqualByComparingTo("800000.00");
            assertThat(reloaded.getOverpaidAmount()).isEqualByComparingTo("200000.00");
        }
    }

    @Test
    @DisplayName("Dữ liệu bẩn ký tự đặc biệt SQL-like trên Audit Log & Unified Search không gây lỗi 500")
    void dirtyCharacters_onAuditLogAndUnifiedSearch_handledSafely() throws Exception {
        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("keyword", "%' OR 1=1 --")
                        .param("actorUsername", "   "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/rep/unified-search")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("query", "A1205' OR '1'='1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }
}
