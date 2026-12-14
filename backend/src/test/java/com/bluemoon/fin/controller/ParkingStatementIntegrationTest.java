package com.bluemoon.fin.controller;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real FIN persistence + authenticated statement endpoints, no live vehicle lookups. */
@SpringBootTest(classes = BlueMoonApplication.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:prk_phase7;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.demo-seed.enabled=false",
        "app.hom.alert-cron=-"
})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ParkingStatementIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserAccountRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtTokenProvider tokens;
    @Autowired FeeTypeRepository feeTypes;
    @Autowired FeePolicyRepository policies;
    @Autowired CollectionPeriodRepository periods;
    @Autowired HouseholdChargeRepository charges;
    @Autowired com.bluemoon.fin.service.ParkingChargeSupport parkingChargeSupport;
    @MockBean AuditLogger auditLogger;

    private String accountant, admin, rm;
    private Long periodId, mixedId;
    private static final String ROOT = "/api/v1/fin/statements";
    private static final LocalDate START = LocalDate.of(2026, 11, 1);

    @BeforeEach
    void setup() {
        accountant = token("p7_acc", UserRole.ACCOUNTANT);
        admin = token("p7_admin", UserRole.ADMIN);
        rm = token("p7_rm", UserRole.RESIDENT_MANAGER);
        String key = UUID.randomUUID().toString().substring(0,8);
        var fee = feeTypes.save(FeeType.builder().code("P7-" + key).name("Phí gửi xe")
                .category(FeeCategory.PARKING).mandatory(true).active(true).build());
        Long bikePolicy = price(fee.getId(), ParkingVehicleType.MOTORBIKE, "70000");
        Long carPolicy = price(fee.getId(), ParkingVehicleType.CAR, "1200000");
        var period = periods.save(CollectionPeriod.builder().feeTypeId(fee.getId())
                .code("P7-" + key).name("Phí gửi xe tháng 11")
                .startDate(START).endDate(START.plusDays(29)).dueDate(START.plusDays(39))
                .status(CollectionPeriodStatus.OPEN).createdBy("admin").build());
        periodId = period.getId();

        // Historical snapshot rows are intentionally independent of live PRK rows.
        mixedId = addCharge(fee.getId(), 101L, "A1205", "1270000", "400000", ChargeStatus.PARTIAL,
                List.of(item(1L, 11L, "59A112345", "MOTORBIKE", bikePolicy, "70000"),
                        item(2L, 22L, "30A67890", "CAR", carPolicy, "1200000"))).getId();
        addCharge(fee.getId(), 102L, "A1206", "70000", "0", ChargeStatus.UNPAID,
                List.of(item(3L, 33L, "59B22222", "MOTORBIKE", bikePolicy, "70000")));
        addCharge(fee.getId(), 103L, "A1207", "70000", "0", ChargeStatus.UNPAID, List.of());
        addCharge(fee.getId(), 101L, "A1205", "70000", "0", ChargeStatus.CANCELLED,
                List.of(item(4L, 44L, "CANCEL999", "MOTORBIKE", bikePolicy, "70000")));
    }

    private String token(String username, UserRole role) {
        var u = users.findByUsername(username).orElseGet(() -> users.save(UserAccount.builder()
                .username(username).passwordHash(encoder.encode("Pass@1234")).fullName(username)
                .role(role).status(UserStatus.ACTIVE).mustChangePassword(false).failedLoginCount(0).build()));
        return "Bearer " + tokens.generateToken(u.getId(), username, role.name(), false);
    }

    private Long price(Long fee, ParkingVehicleType type, String amount) {
        return policies.save(FeePolicy.builder().feeTypeId(fee).calculationMethod(CalculationMethod.PER_VEHICLE)
                .vehicleTypeCode(type).unitPrice(new BigDecimal(amount)).billingCycle(BillingCycle.MONTHLY)
                .effectiveFrom(START.minusMonths(1)).createdBy("admin").build()).getId();
    }

    private ParkingChargeItem item(Long vehicle, Long registration, String plate, String type, Long policy, String amount) {
        return new ParkingChargeItem(vehicle, registration, plate, type, policy,
                new BigDecimal(amount), new BigDecimal(amount));
    }

    private HouseholdCharge addCharge(Long feeId, Long hh, String unit, String due, String paid,
                                      ChargeStatus status, List<ParkingChargeItem> items) {
        HouseholdCharge saved = charges.save(HouseholdCharge.builder().collectionPeriodId(periodId).feeTypeId(feeId)
                .householdId(hh).householdCode("HH-"+unit).unitId(hh+500).unitCode(unit).unitType("APARTMENT")
                .calculationMethod(CalculationMethod.PER_VEHICLE).unitPriceSnapshot(BigDecimal.ZERO)
                .quantitySnapshot(BigDecimal.valueOf(items.size())).parkingItems(new ArrayList<>(items))
                .amountDue(new BigDecimal(due)).amountPaid(new BigDecimal(paid))
                .overpaidAmount(BigDecimal.ZERO).status(status).createdBy("accountant").build());
        parkingChargeSupport.saveItems(saved.getId(), items);
        return saved;
    }

    @Test
    void previewShowsSavedDetailsWithoutDoubleCountingOrCancelledRows() throws Exception {
        mvc.perform(get(ROOT+"/preview").header("Authorization", accountant)
                        .param("collectionPeriodId", periodId.toString()).param("householdIds", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.householdCount").value(1))
                .andExpect(jsonPath("$.data.totalAmountDue").value(1270000))
                .andExpect(jsonPath("$.data.totalAmountPaid").value(400000))
                .andExpect(jsonPath("$.data.totalRemaining").value(870000))
                .andExpect(jsonPath("$.data.statements[0].lines.length()").value(1))
                .andExpect(jsonPath("$.data.statements[0].lines[0].parkingItems.length()").value(2))
                .andExpect(jsonPath("$.data.statements[0].lines[0].parkingItems[0].plateNumber").value("59A112345"))
                .andExpect(jsonPath("$.data.statements[0].lines[0].parkingItems[0].vehicleTypeCode").value("MOTORBIKE"))
                .andExpect(jsonPath("$.data.statements[0].lines[0].parkingItems[0].unitPriceSnapshot").value(70000))
                .andExpect(jsonPath("$.data.statements[0].lines[0].parkingItems[1].plateNumber").value("30A67890"))
                .andExpect(jsonPath("$.data.statements[0].lines[0].parkingItems[1].amountDue").value(1200000))
                .andExpect(jsonPath("$.data.statements[0].lines[0].parkingDetailsUnavailable").value(false));
    }

    @Test
    void legacyChargeHasExplicitMissingDetailFlagAndUnchangedAmount() throws Exception {
        mvc.perform(get(ROOT+"/preview").header("Authorization", accountant)
                        .param("collectionPeriodId", periodId.toString()).param("householdIds", "103", "999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAmountDue").value(70000))
                .andExpect(jsonPath("$.data.statements[0].lines[0].parkingItems").isEmpty())
                .andExpect(jsonPath("$.data.statements[0].lines[0].parkingDetailsUnavailable").value(true))
                .andExpect(jsonPath("$.data.skippedHouseholds[0]").value("Hộ ID 999"));
    }

    @Test
    void scopedExcelIncludesActualPlateRowsWithBlankHouseholdMoneyColumns() throws Exception {
        byte[] content = export("EXCEL", "SUMMARY", "101", "999");
        List<List<String>> rows = sheetRows(content);
        String xml = zipText(content, "xl/worksheets/sheet1.xml");
        assertThat(xml).contains("r=\"E2\" s=\"2\" t=\"n\"><v>1270000</v>",
                "r=\"E3\"/>", "r=\"N3\" s=\"2\" t=\"n\"><v>70000</v>",
                "r=\"E5\" s=\"5\" t=\"n\"><v>1270000</v>", "state=\"frozen\"", "customWidth=\"1\"");
        assertThat(zipText(content, "xl/styles.xml")).contains("numFmtId=\"3\"");
        assertThat(rows).hasSize(6); // header, parent, 2 children, total, skipped
        assertThat(rows.get(1).get(4)).isEqualTo("1270000");
        assertThat(rows.get(1).get(5)).isEqualTo("400000");
        assertThat(rows.get(1).get(6)).isEqualTo("870000");
        for (List<String> row : rows.subList(2,4)) {
            assertThat(row.subList(4,7)).containsExactly("","","");
            assertThat(row.get(9)).isEqualTo(mixedId.toString());
            assertThat(row.get(10)).isEqualTo("CHI TIẾT XE");
        }
        assertThat(rows.get(2).subList(11,15)).containsExactly("59A112345","MOTORBIKE","70000","70000");
        assertThat(rows.get(3).subList(11,15)).containsExactly("30A67890","CAR","1200000","1200000");
        assertThat(rows.get(4).get(4)).isEqualTo("1270000");
        assertThat(rows.get(5).get(1)).isEqualTo("Hộ ID 999");
        assertThat(rows.stream().flatMap(List::stream)).doesNotContain("59B22222","CANCEL999");
        verify(auditLogger).log(argThat(a -> AuditActionType.FIN_STATEMENT_EXPORTED.equals(a.getActionType())));
    }

    @Test
    void excelNoticePreservesLegacyTotalAndDoesNotInventPlates() throws Exception {
        List<List<String>> rows = sheetRows(export("EXCEL", "NOTICE", "103"));
        assertThat(rows).hasSize(4);
        assertThat(rows.get(1).get(4)).isEqualTo("70000");
        assertThat(rows.get(2).get(10)).isEqualTo("THIẾU SNAPSHOT");
        assertThat(rows.get(2).subList(11,15)).containsExactly("","","","");
        assertThat(rows.get(3).get(4)).isEqualTo("70000");
    }

    @Test
    void pdfNoticeContainsBothHistoricalPlatesAndFeeAmounts() throws Exception {
        String text = pdfText(export("PDF", "NOTICE", "101"));
        assertThat(text).contains("59A112345", "30A67890", "70.000", "1.200.000", "1.270.000", "870.000")
                .doesNotContain("59B22222", "CANCEL999");
        // Parent and total cells must each contain the full amount on one PDF text line.
        assertThat(text.lines().filter("1.270.000"::equals).count()).isGreaterThanOrEqualTo(2);
        assertThat(text.lines().filter("870.000"::equals).count()).isGreaterThanOrEqualTo(2);
        verify(auditLogger).log(argThat(a -> AuditActionType.FIN_STATEMENT_EXPORTED.equals(a.getActionType())));
    }

    @Test
    void pdfSummaryContainsAllEligibleHouseholdsAndExcludesCancelledPlate() throws Exception {
        String text = pdfText(export("PDF", "SUMMARY"));
        assertThat(text).contains("59A112345", "30A67890", "59B22222", "1.410.000", "1.010.000")
                .doesNotContain("CANCEL999");
    }

    @Test
    void statementPermissionsAreUnchanged() throws Exception {
        mvc.perform(get(ROOT+"/preview").header("Authorization", admin)
                        .param("collectionPeriodId", periodId.toString())).andExpect(status().isOk());
        mvc.perform(get(ROOT+"/preview").header("Authorization", rm)
                        .param("collectionPeriodId", periodId.toString())).andExpect(status().isForbidden());
        mvc.perform(get(ROOT+"/export").header("Authorization", rm)
                        .param("collectionPeriodId", periodId.toString()).param("format","PDF"))
                .andExpect(status().isForbidden());
        mvc.perform(get(ROOT+"/preview").param("collectionPeriodId", periodId.toString()))
                .andExpect(status().isUnauthorized());
    }

    private byte[] export(String format, String mode, String... householdIds) throws Exception {
        var req = get(ROOT+"/export").header("Authorization", accountant)
                .param("collectionPeriodId", periodId.toString()).param("format",format).param("mode",mode);
        if (householdIds.length > 0) req.param("householdIds", householdIds);
        MvcResult result = mvc.perform(req).andExpect(status().isOk()).andReturn();
        return result.getResponse().getContentAsByteArray();
    }

    private static String zipText(byte[] bytes, String name) throws Exception {
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (name.equals(entry.getName())) return new String(zip.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        throw new AssertionError("Missing XLSX part: " + name);
    }

    private static List<List<String>> sheetRows(byte[] bytes) throws Exception {
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (!entry.getName().equals("xl/worksheets/sheet1.xml")) continue;
                var factory = DocumentBuilderFactory.newInstance();
                factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                var doc = factory.newDocumentBuilder().parse(new ByteArrayInputStream(zip.readAllBytes()));
                var rowNodes = doc.getElementsByTagName("row");
                List<List<String>> result = new ArrayList<>();
                for(int i=0;i<rowNodes.getLength();i++) {
                    var cells = ((Element)rowNodes.item(i)).getElementsByTagName("c");
                    List<String> row = new ArrayList<>();
                    for(int j=0;j<cells.getLength();j++) row.add(cells.item(j).getTextContent().trim());
                    result.add(row);
                }
                return result;
            }
        }
        throw new AssertionError("Missing Excel sheet");
    }

    /**
     * Decode our existing SimplePdfWriter's actual text streams, using its
     * embedded ToUnicode CMaps. Not a general PDF parser; no new library needed.
     */
    private static String pdfText(byte[] bytes) throws Exception {
        String raw = new String(bytes, StandardCharsets.ISO_8859_1);
        assertThat(raw).startsWith("%PDF-");
        Map<Integer,String> objects = new HashMap<>();
        var markers = Pattern.compile("(?m)^(\\d+) 0 obj\\n").matcher(raw);
        while(markers.find()) {
            int end = raw.indexOf("\nendobj", markers.end());
            if(end >= 0) objects.put(Integer.parseInt(markers.group(1)), raw.substring(markers.end(),end));
        }
        Map<Integer,Map<String,String>> cmaps = new HashMap<>();
        for(var object : objects.entrySet()) {
            if (!object.getValue().contains("/Subtype /Type0")) continue;
            var ref = Pattern.compile("/ToUnicode (\\d+) 0 R").matcher(object.getValue());
            if(!ref.find()) continue;
            String cmap = stream(objects.get(Integer.parseInt(ref.group(1))));
            Map<String,String> chars = new HashMap<>();
            var pairs = Pattern.compile("(?m)^<([0-9A-F]{4})> <([0-9A-F]+)>$").matcher(cmap);
            while(pairs.find()) chars.put(pairs.group(1), new String(HexFormat.of().parseHex(pairs.group(2)),StandardCharsets.UTF_16BE));
            cmaps.put(object.getKey(),chars);
        }
        StringBuilder result = new StringBuilder();
        for(int id: new TreeSet<>(objects.keySet())) {
            String page = objects.get(id);
            if (!page.contains("/Type /Page /Parent")) continue;
            Map<String,Map<String,String>> fonts = new HashMap<>();
            var aliases = Pattern.compile("/(F\\d+) (\\d+) 0 R").matcher(page);
            while(aliases.find()) fonts.put(aliases.group(1),cmaps.get(Integer.parseInt(aliases.group(2))));
            var contents = Pattern.compile("/Contents (\\d+) 0 R").matcher(page);
            if(!contents.find()) continue;
            String decoded = stream(objects.get(Integer.parseInt(contents.group(1))));
            var lines = Pattern.compile("BT /(F\\d+) [^\\n]*? <([0-9A-F]+)> Tj ET").matcher(decoded);
            while(lines.find()) {
                String glyphs = lines.group(2);
                var chars = fonts.get(lines.group(1));
                for(int j=0;j<glyphs.length();j+=4) result.append(chars.getOrDefault(glyphs.substring(j,j+4),"?"));
                result.append('\n');
            }
        }
        return result.toString();
    }

    private static String stream(String object) throws Exception {
        int start = object.indexOf("stream\n")+7;
        var length = Pattern.compile("/Length (\\d+)").matcher(object.substring(0,start));
        if (!length.find()) throw new AssertionError("Missing PDF stream length");
        byte[] data = object.substring(start,start+Integer.parseInt(length.group(1))).getBytes(StandardCharsets.ISO_8859_1);
        if(object.substring(0,start).contains("/FlateDecode")) {
            try(var unzip = new InflaterInputStream(new ByteArrayInputStream(data))) {
                data = unzip.readAllBytes();
            }
        }
        return new String(data,StandardCharsets.ISO_8859_1);
    }
}
