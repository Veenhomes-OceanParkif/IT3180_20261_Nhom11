package com.bluemoon.fin.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.util.SimplePdfWriter;
import com.bluemoon.common.util.StatementXlsxExporter;
import com.bluemoon.fin.dto.ChargeStatementResponse;
import com.bluemoon.fin.dto.ChargeStatementResponse.HouseholdStatement;
import com.bluemoon.fin.dto.ChargeStatementResponse.Line;
import com.bluemoon.fin.dto.ParkingChargeLineResponse;
import com.bluemoon.fin.entity.CalculationMethod;
import com.bluemoon.fin.entity.ChargeItem;
import com.bluemoon.fin.repository.ChargeItemRepository;
import com.bluemoon.fin.entity.ChargeStatus;
import com.bluemoon.fin.entity.CollectionPeriod;
import com.bluemoon.fin.entity.FeeType;
import com.bluemoon.fin.entity.HouseholdCharge;
import com.bluemoon.fin.repository.CollectionPeriodRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import com.bluemoon.fin.repository.HouseholdChargeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lập bảng kê / thông báo thu phí và xuất PDF/Excel để in – UC-FIN-008 (Sprint 2, WBS 3.2.8, FR-FIN-011, BR-FIN-016).
 * Chỉ đọc dữ liệu; không gửi Email/SMS. Mọi lần xuất file ghi Audit Log (BR-REP-002).
 */
@Service
@RequiredArgsConstructor
public class ChargeStatementService {

    public enum Format { PDF, EXCEL }

    /** NOTICE: mỗi hộ một trang thông báo; SUMMARY: bảng kê tổng hợp toàn kỳ (LC1). */
    public enum Mode { NOTICE, SUMMARY }

    public record ExportFile(byte[] content, String filename, String contentType) { }

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DecimalFormatSymbols VN = symbols();

    private final HouseholdChargeRepository householdChargeRepository;
    private final CollectionPeriodRepository collectionPeriodRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final AuditLogger auditLogger;
    private final ChargeItemRepository chargeItemRepository;

    // ------------------------------------------------------------------ preview

    /**
     * Tổng hợp bảng kê theo kỳ. householdIds rỗng/null = toàn bộ hộ có nghĩa vụ trong kỳ.
     */
    @Transactional(readOnly = true)
    public ChargeStatementResponse buildStatement(Long collectionPeriodId, Collection<Long> householdIds) {
        if (collectionPeriodId == null) {
            throw BlueMoonException.badRequest("Vui lòng chọn kỳ thu");
        }
        CollectionPeriod period = collectionPeriodRepository.findById(collectionPeriodId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy kỳ thu"));

        List<HouseholdCharge> all = householdChargeRepository
                .findByCollectionPeriodIdAndStatusNot(collectionPeriodId, ChargeStatus.CANCELLED);
        if (all.isEmpty()) {                                           // UC-FIN-008 2.1
            throw BlueMoonException.badRequest(
                    "Kỳ thu " + period.getCode() + " chưa sinh nghĩa vụ, vui lòng sinh nghĩa vụ trước (UC-FIN-004)");
        }

        Set<Long> scope = householdIds == null ? Set.of() : new LinkedHashSet<>(householdIds);
        List<HouseholdCharge> charges = scope.isEmpty() ? all
                : all.stream().filter(c -> scope.contains(c.getHouseholdId())).toList();

        List<String> skipped = new ArrayList<>();                      // UC-FIN-008 4.1
        Set<Long> present = charges.stream().map(HouseholdCharge::getHouseholdId).collect(Collectors.toSet());
        for (Long id : scope) {
            if (!present.contains(id)) skipped.add("Hộ ID " + id);
        }
        if (charges.isEmpty()) {
            throw BlueMoonException.badRequest("Không có hộ nào có nghĩa vụ thu trong phạm vi đã chọn");
        }

        Set<Long> feeTypeIds = charges.stream().map(HouseholdCharge::getFeeTypeId).collect(Collectors.toSet());
        feeTypeIds.add(period.getFeeTypeId());
        Map<Long, FeeType> feeTypes = feeTypeRepository.findAllById(feeTypeIds).stream()
                .collect(Collectors.toMap(FeeType::getId, Function.identity()));

        List<Long> parkingChargeIds = charges.stream()
                .filter(c -> c.getCalculationMethod() == CalculationMethod.PER_VEHICLE)
                .map(HouseholdCharge::getId).toList();
        Map<Long, List<ChargeItem>> storedItems = parkingChargeIds.isEmpty() ? Map.of()
                : chargeItemRepository.findByChargeIdInOrderByChargeIdAscPlateNumberAsc(parkingChargeIds)
                .stream().collect(Collectors.groupingBy(ChargeItem::getChargeId));

        Map<Long, List<HouseholdCharge>> byHousehold = charges.stream()
                .sorted(Comparator.comparing(HouseholdCharge::getUnitCode, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(HouseholdCharge::getId))
                .collect(Collectors.groupingBy(HouseholdCharge::getHouseholdId, LinkedHashMap::new, Collectors.toList()));

        BigDecimal sumDue = BigDecimal.ZERO, sumPaid = BigDecimal.ZERO, sumRemain = BigDecimal.ZERO;
        List<HouseholdStatement> statements = new ArrayList<>();
        for (List<HouseholdCharge> group : byHousehold.values()) {
            HouseholdCharge first = group.get(0);
            BigDecimal due = BigDecimal.ZERO, paid = BigDecimal.ZERO, remain = BigDecimal.ZERO;
            List<Line> lines = new ArrayList<>();
            for (HouseholdCharge c : group) {
                FeeType ft = feeTypes.get(c.getFeeTypeId());
                List<ParkingChargeLineResponse> parkingItems = c.getCalculationMethod() == CalculationMethod.PER_VEHICLE
                        ? ParkingChargeLineResponse.fromStored(storedItems.getOrDefault(c.getId(), List.of()))
                        : List.of();
                lines.add(Line.builder()
                        .chargeId(c.getId())
                        .feeTypeName(ft != null ? ft.getName() : "Khoản thu #" + c.getFeeTypeId())
                        .formula(formula(c, parkingItems))
                        .parkingItems(parkingItems)
                        .items(storedItems.getOrDefault(c.getId(), List.of()).stream()
                                .map(i -> new ChargeStatementResponse.VehicleItem(i.getPlateNumber(),
                                        i.getVehicleTypeCode(), i.getUnitPriceSnapshot(), i.getAmount())).toList())
                        .parkingDetailsUnavailable(c.getCalculationMethod() == CalculationMethod.PER_VEHICLE
                                && parkingItems.isEmpty())
                        .amountDue(c.getAmountDue())
                        .amountPaid(c.getAmountPaid())
                        .remaining(c.getRemainingAmount())
                        .status(c.getStatus().name())
                        .build());
                due = due.add(c.getAmountDue());
                paid = paid.add(c.getAmountPaid());
                remain = remain.add(c.getRemainingAmount());
            }
            statements.add(HouseholdStatement.builder()
                    .householdId(first.getHouseholdId()).householdCode(first.getHouseholdCode())
                    .unitId(first.getUnitId()).unitCode(first.getUnitCode())
                    .lines(lines).totalDue(due).totalPaid(paid).totalRemaining(remain).build());
            sumDue = sumDue.add(due);
            sumPaid = sumPaid.add(paid);
            sumRemain = sumRemain.add(remain);
        }

        FeeType periodFee = feeTypes.get(period.getFeeTypeId());
        return ChargeStatementResponse.builder()
                .collectionPeriodId(period.getId())
                .collectionPeriodCode(period.getCode())
                .collectionPeriodName(period.getName())
                .feeTypeName(periodFee != null ? periodFee.getName() : null)
                .startDate(period.getStartDate()).endDate(period.getEndDate()).dueDate(period.getDueDate())
                .householdCount(statements.size())
                .totalAmountDue(sumDue).totalAmountPaid(sumPaid).totalRemaining(sumRemain)
                .statements(statements)
                .skippedHouseholds(skipped)
                .build();
    }

    // ------------------------------------------------------------------ export

    @Transactional(readOnly = true)
    public ExportFile export(Long collectionPeriodId, Collection<Long> householdIds, Format format, Mode mode,
                             Long actorId, String actorUsername, String actorRole, String clientIp) {
        if (format == null) {
            throw BlueMoonException.badRequest("Vui lòng chọn định dạng xuất (PDF hoặc Excel)");
        }
        Mode m = mode == null ? Mode.NOTICE : mode;
        ChargeStatementResponse st = buildStatement(collectionPeriodId, householdIds);

        byte[] content;
        String filename;
        String contentType;
        try {
            String base = (m == Mode.NOTICE ? "thong-bao-thu-phi-" : "bang-ke-thu-phi-") + st.getCollectionPeriodCode();
            if (format == Format.PDF) {
                content = renderPdf(st, m);
                filename = base + ".pdf";
                contentType = "application/pdf";
            } else {
                content = renderExcel(st);
                filename = base + ".xlsx";
                contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            }
        } catch (RuntimeException e) {                                  // UC-FIN-008 5.1
            throw BlueMoonException.internalError("Không tạo được tệp bảng kê, vui lòng thử lại");
        }

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId).actorUsername(actorUsername).actorRole(actorRole)
                .actionType(AuditActionType.FIN_STATEMENT_EXPORTED)
                .targetType(AuditTargetType.COLLECTION_PERIOD)
                .targetId(String.valueOf(collectionPeriodId))
                .details(String.format("Xuất %s kỳ %s (%s): %d hộ, tổng phải thu %s",
                        m == Mode.NOTICE ? "thông báo thu phí" : "bảng kê tổng hợp",
                        st.getCollectionPeriodCode(), format, st.getHouseholdCount(), money(st.getTotalAmountDue())))
                .clientIp(clientIp)
                .build());
        return new ExportFile(content, filename, contentType);
    }

    // ------------------------------------------------------------------ renderers

    byte[] renderPdf(ChargeStatementResponse st, Mode mode) {
        SimplePdfWriter pdf = new SimplePdfWriter();
        float[] noticeW = {30, 110, 126, 83, 83, 83};
        boolean[] noticeR = {false, false, false, true, true, true};
        if (mode == Mode.NOTICE) {
            boolean firstPage = true;
            for (HouseholdStatement hs : st.getStatements()) {
                if (!firstPage) pdf.newPage();
                firstPage = false;
                header(pdf, "THÔNG BÁO THU PHÍ");
                pdf.paragraph(st.getCollectionPeriodName() + " (" + st.getCollectionPeriodCode() + ")", 11, true, 1);
                pdf.space(8);
                pdf.paragraph("Căn hộ: " + hs.getUnitCode() + "      Mã hộ: " + hs.getHouseholdCode(), 11, true, 0);
                pdf.paragraph("Thời gian thu: " + date(st.getStartDate()) + " – " + date(st.getEndDate())
                        + "      Hạn nộp: " + date(st.getDueDate()), 10, false, 0);
                pdf.space(8);
                if (hs.getLines().stream().anyMatch(ChargeStatementService::hasParkingDetail)) {
                    pdf.paragraph("Chi tiết xe đã nằm trong khoản phải thu; không cộng thêm. Đã thu và còn nợ tính theo nghĩa vụ của hộ.", 9, false, 0);
                    pdf.space(4);
                }
                pdf.row(noticeW, new String[]{"STT", "Khoản thu", "Công thức", "Phải thu", "Đã thu", "Còn nợ"},
                        noticeR, true, true, 9.5f);
                int i = 1;
                for (Line l : hs.getLines()) {
                    pdf.row(noticeW, new String[]{String.valueOf(i++), l.getFeeTypeName(), l.getFormula(),
                            money(l.getAmountDue()), money(l.getAmountPaid()), money(l.getRemaining())},
                            noticeR, false, false, 9.5f);
                    for (ParkingChargeLineResponse item : parkingItems(l)) {
                        pdf.row(noticeW, new String[]{"", "Chi tiết xe: " + nz(item.plateNumber()),
                                parkingDetailFormula(item), "", "", ""}, noticeR, false, false, 8.5f);
                    }
                    if (l.isParkingDetailsUnavailable()) {
                        pdf.row(noticeW, new String[]{"", "Chi tiết xe", legacyDetailNote(), "", "", ""},
                                noticeR, false, false, 8.5f);
                    }
                }
                pdf.row(noticeW, new String[]{"", "TỔNG CỘNG", "", money(hs.getTotalDue()),
                        money(hs.getTotalPaid()), money(hs.getTotalRemaining())}, noticeR, true, false, 9.5f);
                pdf.space(10);
                pdf.paragraph("Số tiền còn phải nộp: " + money(hs.getTotalRemaining()) + " đồng, hạn nộp "
                        + date(st.getDueDate()) + ".", 11, true, 0);
                pdf.space(6);
                pdf.paragraph("Vui lòng nộp phí cho Ban quản trị chung cư BlueMoon đúng hạn. "
                        + "Thông báo này được lập từ số liệu snapshot tại thời điểm sinh nghĩa vụ thu.", 9, false, 0);
            }
        } else {
            header(pdf, "BẢNG KÊ THU PHÍ");
            pdf.paragraph(st.getCollectionPeriodName() + " (" + st.getCollectionPeriodCode() + ") – hạn nộp "
                    + date(st.getDueDate()), 11, true, 1);
            pdf.space(8);
            float[] w = {30, 48, 70, 118, 83, 83, 83};
            boolean[] r = {false, false, false, false, true, true, true};
            String[] head = {"STT", "Căn hộ", "Mã hộ", "Khoản thu / Công thức", "Phải thu", "Đã thu", "Còn nợ"};
            if (st.getStatements().stream().flatMap(h -> h.getLines().stream())
                    .anyMatch(ChargeStatementService::hasParkingDetail)) {
                pdf.paragraph("Chi tiết xe đã nằm trong khoản phải thu; không cộng thêm. Đã thu và còn nợ tính theo nghĩa vụ của hộ.", 9, false, 0);
                pdf.space(4);
            }
            pdf.row(w, head, r, true, true, 9f);
            int i = 1;
            for (HouseholdStatement hs : st.getStatements()) {
                for (Line l : hs.getLines()) {
                    pdf.row(w, new String[]{String.valueOf(i++), hs.getUnitCode(), hs.getHouseholdCode(),
                            l.getFeeTypeName() + ": " + l.getFormula(),
                            money(l.getAmountDue()), money(l.getAmountPaid()), money(l.getRemaining())}, r, false, false, 9f);
                    for (ParkingChargeLineResponse item : parkingItems(l)) {
                        pdf.row(w, new String[]{"", nz(hs.getUnitCode()), nz(hs.getHouseholdCode()),
                                "Chi tiết xe: " + nz(item.plateNumber()) + "\n" + parkingDetailFormula(item),
                                "", "", ""}, r, false, false, 8.5f);
                    }
                    if (l.isParkingDetailsUnavailable()) {
                        pdf.row(w, new String[]{"", nz(hs.getUnitCode()), nz(hs.getHouseholdCode()),
                                legacyDetailNote(), "", "", ""}, r, false, false, 8.5f);
                    }
                }
            }
            pdf.row(w, new String[]{"", "", "", "TỔNG CỘNG (" + st.getHouseholdCount() + " hộ)",
                    money(st.getTotalAmountDue()), money(st.getTotalAmountPaid()), money(st.getTotalRemaining())},
                    r, true, false, 9f);
        }
        if (st.getSkippedHouseholds() != null && !st.getSkippedHouseholds().isEmpty()) {
            pdf.space(8);
            pdf.paragraph("Hộ bị bỏ qua (không có nghĩa vụ trong kỳ): " + String.join(", ", st.getSkippedHouseholds()), 9, false, 0);
        }
        return pdf.toBytes();
    }

    byte[] renderExcel(ChargeStatementResponse st) {
        boolean withParking = st.getStatements().stream().flatMap(h -> h.getLines().stream())
                .anyMatch(ChargeStatementService::hasParkingDetail);
        List<String> headers = new ArrayList<>(List.of("Căn hộ", "Mã hộ", "Khoản thu", "Công thức", "Phải thu", "Đã thu", "Còn nợ",
                "Trạng thái", "Hạn nộp"));
        if (withParking) {
            headers.addAll(List.of("Mã nghĩa vụ", "Loại dòng", "Biển số", "Loại xe",
                    "Đơn giá xe", "Phí xe (đã gồm trong phải thu)"));
        }
        List<List<String>> rows = new ArrayList<>();
        for (HouseholdStatement hs : st.getStatements()) {
            for (Line l : hs.getLines()) {
                List<String> parent = new ArrayList<>(List.of(nz(hs.getUnitCode()), nz(hs.getHouseholdCode()),
                        nz(l.getFeeTypeName()), nz(l.getFormula()), excelNumber(l.getAmountDue()), excelNumber(l.getAmountPaid()),
                        excelNumber(l.getRemaining()), nz(l.getStatus()), date(st.getDueDate())));
                if (withParking) {
                    parent.addAll(List.of(String.valueOf(l.getChargeId()), "NGHĨA VỤ", "", "", "", ""));
                }
                rows.add(parent);
                for (ParkingChargeLineResponse item : parkingItems(l)) {
                    // Leave the three household money columns empty to prevent double counting.
                    rows.add(List.of(nz(hs.getUnitCode()), nz(hs.getHouseholdCode()), nz(l.getFeeTypeName()),
                            parkingDetailFormula(item), "", "", "", "", "",
                            String.valueOf(l.getChargeId()), "CHI TIẾT XE", nz(item.plateNumber()),
                            nz(item.vehicleTypeCode()), excelNumber(item.unitPriceSnapshot()), excelNumber(item.amountDue())));
                }
                if (l.isParkingDetailsUnavailable()) {
                    rows.add(List.of(nz(hs.getUnitCode()), nz(hs.getHouseholdCode()), nz(l.getFeeTypeName()),
                            legacyDetailNote(), "", "", "", "", "",
                            String.valueOf(l.getChargeId()), "THIẾU SNAPSHOT", "", "", "", ""));
                }
            }
        }
        List<String> total = new ArrayList<>(List.of("TỔNG CỘNG", String.valueOf(st.getHouseholdCount()) + " hộ", "", "",
                excelNumber(st.getTotalAmountDue()), excelNumber(st.getTotalAmountPaid()), excelNumber(st.getTotalRemaining()), "", ""));
        if (withParking) total.addAll(List.of("", "", "", "", "", ""));
        rows.add(total);
        if (st.getSkippedHouseholds() != null) {
            for (String skipped : st.getSkippedHouseholds()) {
                List<String> row = new ArrayList<>(List.of("Hộ bị bỏ qua", skipped, "", "Không có nghĩa vụ trong kỳ",
                        "", "", "", "", ""));
                if (withParking) row.addAll(List.of("", "", "", "", "", ""));
                rows.add(row);
            }
        }
        // Excel sheet names allow at most 31 characters and forbid certain punctuation.
        String sheetName = "Bang ke " + st.getCollectionPeriodCode();
        for (char forbidden : new char[]{'\\', '[', ']', '*', '/', '?', ':', '\''}) {
            sheetName = sheetName.replace(forbidden, '_');
        }
        if (sheetName.length() > 31) sheetName = sheetName.substring(0, 31);
        return StatementXlsxExporter.exportSheet(sheetName, headers, rows);
    }

    /** Excel numeric payload, locale-independent; no grouping or display rounding. */
    private static String excelNumber(BigDecimal value) {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }

    private static List<ParkingChargeLineResponse> parkingItems(Line line) {
        return line.getParkingItems() == null ? List.of() : line.getParkingItems();
    }

    private static boolean hasParkingDetail(Line line) {
        return !parkingItems(line).isEmpty() || line.isParkingDetailsUnavailable();
    }

    private static String parkingDetailFormula(ParkingChargeLineResponse item) {
        String type = switch (nz(item.vehicleTypeCode())) {
            case "MOTORBIKE" -> "Xe máy (MOTORBIKE)";
            case "CAR" -> "Ô tô (CAR)";
            default -> nz(item.vehicleTypeCode());
        };
        return type + ": 1 × " + money(item.unitPriceSnapshot()) + " = " + money(item.amountDue());
    }

    private static String legacyDetailNote() {
        return "Không có snapshot chi tiết từng xe; giữ nguyên số tiền đã sinh.";
    }

    private static void header(SimplePdfWriter pdf, String title) {
        pdf.paragraph("BAN QUẢN TRỊ CHUNG CƯ BLUEMOON", 12, true, 1);
        pdf.paragraph(title, 14, true, 1);
        pdf.hr();
    }

    // ------------------------------------------------------------------ formatting helpers

    /** Công thức hiển thị từ snapshot (BR-FIN-002, BR-FIN-005). */
    static String formula(HouseholdCharge c) {
        return formula(c, ParkingChargeLineResponse.from(c.getParkingItems()));
    }

    static String formula(HouseholdCharge c, List<ParkingChargeLineResponse> items) {
        BigDecimal price = c.getUnitPriceSnapshot();
        return switch (c.getCalculationMethod()) {
            case PER_AREA -> decimal2(c.getAreaM2Snapshot()) + " m² × " + money(price) + " = " + money(c.getAmountDue());
            case FIXED_PER_HOUSEHOLD -> "Cố định " + money(price) + " / hộ";
            case PER_VEHICLE -> items.isEmpty() ? "Phí gửi xe (snapshot tổng): " + money(c.getAmountDue())
                    : items.stream().allMatch(i -> i.unitPriceSnapshot().compareTo(price) == 0)
                    ? quantity(c.getQuantitySnapshot()) + " xe × " + money(price) + " = " + money(c.getAmountDue())
                    : quantity(c.getQuantitySnapshot()) + " xe (tổng phí theo từng xe) = " + money(c.getAmountDue());
            case MANUAL_AMOUNT -> "Nhập tay: " + money(c.getAmountDue());
        };
    }

    /** 598500 -> "598.500"; có phần lẻ thì giữ 2 chữ số: "598.500,50". */
    static String money(BigDecimal v) {
        if (v == null) return "0";
        boolean whole = v.stripTrailingZeros().scale() <= 0;
        return new DecimalFormat(whole ? "#,##0" : "#,##0.00", VN).format(v);
    }

    /** Diện tích luôn 2 chữ số thập phân: 85.5 -> "85,50". */
    static String decimal2(BigDecimal v) {
        return v == null ? "0,00" : new DecimalFormat("#,##0.00", VN).format(v);
    }

    private static String quantity(BigDecimal v) {
        return v == null ? "0" : new DecimalFormat("#,##0.##", VN).format(v);
    }

    private static String date(LocalDate d) {
        return d == null ? "" : d.format(DMY);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static DecimalFormatSymbols symbols() {
        DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.ROOT);
        s.setGroupingSeparator('.');
        s.setDecimalSeparator(',');
        return s;
    }
}
