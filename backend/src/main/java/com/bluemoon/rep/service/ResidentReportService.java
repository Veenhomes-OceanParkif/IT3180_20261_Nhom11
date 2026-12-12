package com.bluemoon.rep.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.ResidentReportQueryProvider;
import com.bluemoon.common.integration.ResidentReportQueryProvider.MonthlyResidencySnapshot;
import com.bluemoon.common.integration.ResidentReportQueryProvider.ResidentChangeEventItem;
import com.bluemoon.common.integration.ResidentReportQueryProvider.ResidentSnapshotItem;
import com.bluemoon.common.util.SimplePdfWriter;
import com.bluemoon.common.util.SimpleXlsxExporter;
import com.bluemoon.rep.dto.ResidentMonthlyReportResponse;
import com.bluemoon.rep.dto.ResidentMonthlyReportResponse.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Nghiệp vụ Báo cáo tổng hợp nhân khẩu & biến động theo tháng (UC-REP-003, WBS 3.5.2, FR-REP-003)
 * và Xuất báo cáo theo biểu mẫu Excel / PDF (UC-REP-004, FR-REP-004, BR-REP-001..003).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ResidentReportService {

    public static final String TYPE_FULL_SUMMARY        = "FULL_SUMMARY";
    public static final String TYPE_DEMOGRAPHICS_ONLY   = "DEMOGRAPHICS_ONLY";
    public static final String TYPE_CHANGES_ONLY        = "CHANGES_ONLY";
    public static final String TYPE_TEMPORARY_RESIDENCY = "TEMPORARY_RESIDENCY";

    public static final String TEMPLATE_GENERAL   = "GENERAL";
    public static final String TEMPLATE_AUTHORITY = "AUTHORITY";

    public static final String FORMAT_XLSX = "XLSX";
    public static final String FORMAT_PDF  = "PDF";

    private static final Pattern MM_YYYY_PATTERN = Pattern.compile("^(\\d{1,2})/(\\d{4})$");
    private static final Pattern YYYY_MM_PATTERN = Pattern.compile("^(\\d{4})-(\\d{1,2})$");
    private static final DateTimeFormatter DMY_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ResidentReportQueryProvider residentReportQueryProvider;
    private final AuditLogger auditLogger;

    @Value("${app.rep.resident-report.child-max-age:15}")
    private int defaultChildMaxAge;

    @Value("${app.rep.resident-report.working-min-age:16}")
    private int defaultWorkingMinAge;

    @Value("${app.rep.resident-report.working-max-age:60}")
    private int defaultWorkingMaxAge;

    @Value("${app.rep.resident-report.sla-ms:5000}")
    private long slaThresholdMs;

    public record ExportedReportFile(
            byte[] content,
            String filename,
            String contentType,
            String appliedTemplate,
            boolean templateFallback,
            String fallbackNotice
    ) {}

    @Transactional(readOnly = true)
    public ResidentMonthlyReportResponse generateReport(String rawPeriod,
                                                        Integer year,
                                                        Integer month,
                                                        String rawReportType,
                                                        Integer childMaxAgeOverride,
                                                        Integer workingMinAgeOverride,
                                                        Integer workingMaxAgeOverride) {
        long startNs = System.nanoTime();

        YearMonth ym = resolveAndValidatePeriod(rawPeriod, year, month);
        String reportType = normalizeReportType(rawReportType);
        AgeThresholdInfo thresholds = resolveAgeThresholds(
                childMaxAgeOverride, workingMinAgeOverride, workingMaxAgeOverride);

        MonthlyResidencySnapshot snapshot = residentReportQueryProvider.queryMonthlySnapshot(ym);

        List<String> warnings = new ArrayList<>();
        if (!snapshot.dataAvailable() && snapshot.warning() != null && !snapshot.warning().isBlank()) {
            warnings.add(snapshot.warning());
        }

        LocalDate refDate = snapshot.referenceDate() != null ? snapshot.referenceDate() : ym.atEndOfMonth();
        List<ResidentSnapshotItem> rawResidents = snapshot.activeResidents() != null
                ? snapshot.activeResidents() : List.of();
        List<ResidentChangeEventItem> rawChanges = snapshot.monthlyChanges() != null
                ? snapshot.monthlyChanges() : List.of();

        int male = 0;
        int female = 0;
        int otherGender = 0;
        int children = 0;
        int working = 0;
        int senior = 0;
        int permanent = 0;
        int tempRes = 0;
        int tempAbs = 0;

        List<ResidentReportItem> residentItems = new ArrayList<>(rawResidents.size());
        for (ResidentSnapshotItem r : rawResidents) {
            if ("MALE".equalsIgnoreCase(r.gender())) {
                male++;
            } else if ("FEMALE".equalsIgnoreCase(r.gender())) {
                female++;
            } else {
                otherGender++;
            }

            int age = computeAge(r.dateOfBirth(), refDate);
            String ageGroup;
            if (age <= thresholds.getChildMaxAge()) {
                children++;
                ageGroup = "Trẻ em (≤ " + thresholds.getChildMaxAge() + ")";
            } else if (age >= thresholds.getWorkingMinAge() && age <= thresholds.getWorkingMaxAge()) {
                working++;
                ageGroup = "Lao động (" + thresholds.getWorkingMinAge() + "–" + thresholds.getWorkingMaxAge() + ")";
            } else {
                senior++;
                ageGroup = "Trên tuổi lao động (> " + thresholds.getWorkingMaxAge() + ")";
            }

            String resType = r.residenceType() != null ? r.residenceType() : "PERMANENT_RESIDENCE";
            switch (resType) {
                case "TEMPORARY_RESIDENCE" -> tempRes++;
                case "TEMPORARY_ABSENCE" -> tempAbs++;
                default -> permanent++;
            }

            if (shouldIncludeResidentRow(reportType, resType)) {
                residentItems.add(ResidentReportItem.builder()
                        .residentId(r.residentId())
                        .fullName(r.fullName())
                        .dateOfBirth(r.dateOfBirth())
                        .age(age)
                        .ageGroup(ageGroup)
                        .gender(r.gender())
                        .genderLabel(genderLabel(r.gender()))
                        .nationalId(r.fullNationalId() != null ? r.fullNationalId() : r.maskedNationalId())
                        .unitCode(r.unitCode())
                        .floorNumber(r.floorNumber())
                        .householdCode(r.householdCode())
                        .relationshipToHead(r.relationshipToHead())
                        .head(r.head())
                        .residenceType(resType)
                        .residenceTypeLabel(residenceTypeLabel(resType))
                        .joinedOn(r.joinedOn())
                        .build());
            }
        }

        ChangeSummary changeSummary = summarizeChanges(rawChanges);
        List<MonthlyChangeItem> changeItems = shouldIncludeChanges(reportType)
                ? rawChanges.stream().map(c -> toChangeItem(c, true)).toList()
                : List.of();

        String periodDisplay = String.format("%02d/%04d", ym.getMonthValue(), ym.getYear());
        boolean isEmpty = snapshot.totalActiveHouseholds() == 0
                && rawResidents.isEmpty()
                && rawChanges.isEmpty();
        String notice = isEmpty
                ? "Không có dữ liệu cư trú hoặc biến động nhân khẩu trong kỳ " + periodDisplay + "."
                : null;

        checkSla(startNs, ym, reportType, warnings);

        return ResidentMonthlyReportResponse.builder()
                .reportType(reportType)
                .reportTypeLabel(reportTypeLabel(reportType))
                .period(ym.toString())
                .periodDisplay(periodDisplay)
                .periodStart(snapshot.periodStart())
                .periodEnd(snapshot.periodEnd())
                .referenceDate(refDate)
                .dataAvailable(snapshot.dataAvailable())
                .empty(isEmpty)
                .notice(notice)
                .warnings(warnings.isEmpty() ? null : warnings)
                .ageThresholds(thresholds)
                .totalActiveUnits(snapshot.totalActiveUnits())
                .occupiedUnits(snapshot.occupiedUnits())
                .vacantUnits(snapshot.vacantUnits())
                .totalActiveHouseholds(snapshot.totalActiveHouseholds())
                .newHouseholdsInMonth(snapshot.newHouseholdsInMonth())
                .endedHouseholdsInMonth(snapshot.endedHouseholdsInMonth())
                .totalResidents(rawResidents.size())
                .maleCount(male)
                .femaleCount(female)
                .otherGenderCount(otherGender)
                .childrenCount(children)
                .workingAgeCount(working)
                .seniorCount(senior)
                .permanentResidenceCount(permanent)
                .temporaryResidenceCount(tempRes)
                .temporaryAbsenceCount(tempAbs)
                .changeSummary(changeSummary)
                .residents(residentItems)
                .monthlyChanges(changeItems)
                .build();
    }

    /**
     * Xuất báo cáo tổng hợp nhân khẩu & biến động ra Excel (.xlsx) hoặc PDF (.pdf)
     * theo biểu mẫu (UC-REP-004, FR-REP-004, BR-REP-002).
     */
    @Transactional
    public ExportedReportFile exportReport(String rawPeriod,
                                           Integer year,
                                           Integer month,
                                           String rawReportType,
                                           Integer childMaxAgeOverride,
                                           Integer workingMinAgeOverride,
                                           Integer workingMaxAgeOverride,
                                           String rawTemplate,
                                           String rawFormat,
                                           Long actorId,
                                           String actorUsername,
                                           String actorRole,
                                           String clientIp) {
        String format = normalizeFormat(rawFormat);
        TemplateResolution tpl = resolveTemplate(rawTemplate);

        YearMonth ym = resolveAndValidatePeriod(rawPeriod, year, month);
        String reportType = normalizeReportType(rawReportType);
        AgeThresholdInfo thresholds = resolveAgeThresholds(
                childMaxAgeOverride, workingMinAgeOverride, workingMaxAgeOverride);

        MonthlyResidencySnapshot snapshot = residentReportQueryProvider.queryMonthlySnapshot(ym);
        ResidentMonthlyReportResponse report = generateReport(
                ym.toString(), null, null, reportType,
                thresholds.getChildMaxAge(), thresholds.getWorkingMinAge(), thresholds.getWorkingMaxAge());

        boolean includeFullSensitive = TEMPLATE_AUTHORITY.equals(tpl.appliedTemplate());

        byte[] fileBytes = FORMAT_PDF.equals(format)
                ? buildPdfBytes(report, snapshot, tpl, includeFullSensitive, actorUsername)
                : buildXlsxBytes(report, snapshot, tpl, includeFullSensitive, actorUsername);

        String ext = FORMAT_PDF.equals(format) ? "pdf" : "xlsx";
        String contentType = FORMAT_PDF.equals(format)
                ? "application/pdf"
                : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        String filename = "bao-cao-nhan-khau-" + ym + "-" + tpl.appliedTemplate().toLowerCase(Locale.ROOT) + "." + ext;

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.REP_RESIDENT_REPORT_EXPORTED)
                .targetType(AuditTargetType.REPORT)
                .targetId(ym.toString())
                .details(String.format(
                        "Xuất báo cáo nhân khẩu kỳ %s (loại=%s, biểu mẫu=%s%s, định dạng=%s, hộ=%d, nhân khẩu=%d, biến động=%d)",
                        report.getPeriodDisplay(),
                        reportType,
                        tpl.appliedTemplate(),
                        tpl.fallback() ? " [fallback từ '" + rawTemplate + "']" : "",
                        format,
                        report.getTotalActiveHouseholds(),
                        report.getTotalResidents(),
                        report.getChangeSummary().getTotalEvents()))
                .clientIp(clientIp)
                .build());

        return new ExportedReportFile(
                fileBytes,
                filename,
                contentType,
                tpl.appliedTemplate(),
                tpl.fallback(),
                tpl.notice()
        );
    }

    static YearMonth resolveAndValidatePeriod(String rawPeriod, Integer year, Integer month) {
        YearMonth ym;
        if (rawPeriod != null && !rawPeriod.isBlank()) {
            String trimmed = rawPeriod.trim();
            Matcher m1 = MM_YYYY_PATTERN.matcher(trimmed);
            Matcher m2 = YYYY_MM_PATTERN.matcher(trimmed);
            int y;
            int m;
            if (m1.matches()) {
                m = Integer.parseInt(m1.group(1));
                y = Integer.parseInt(m1.group(2));
            } else if (m2.matches()) {
                y = Integer.parseInt(m2.group(1));
                m = Integer.parseInt(m2.group(2));
            } else {
                throw BlueMoonException.badRequest(
                        "Kỳ báo cáo '" + trimmed + "' không hợp lệ: vui lòng dùng định dạng MM/YYYY (vd: 11/2026) hoặc YYYY-MM (vd: 2026-11)");
            }
            ym = validateYearMonth(y, m);
        } else if (year != null && month != null) {
            ym = validateYearMonth(year, month);
        } else {
            throw BlueMoonException.badRequest(
                    "Vui lòng chọn kỳ báo cáo tháng/năm hợp lệ (tham số period dạng MM/YYYY hoặc YYYY-MM)");
        }

        YearMonth current = YearMonth.now();
        if (ym.isAfter(current)) {
            throw BlueMoonException.badRequest(String.format(
                    "Kỳ báo cáo %02d/%04d không hợp lệ: không được vượt quá tháng hiện tại (%02d/%04d)",
                    ym.getMonthValue(), ym.getYear(), current.getMonthValue(), current.getYear()));
        }
        return ym;
    }

    private static YearMonth validateYearMonth(int year, int month) {
        if (year < 2000 || year > 2100 || month < 1 || month > 12) {
            throw BlueMoonException.badRequest(
                    "Kỳ báo cáo không hợp lệ: tháng phải từ 01 đến 12 và năm trong khoảng 2000–2100");
        }
        return YearMonth.of(year, month);
    }

    static String normalizeReportType(String raw) {
        if (raw == null || raw.isBlank()) {
            return TYPE_FULL_SUMMARY;
        }
        String up = raw.trim().toUpperCase(Locale.ROOT);
        return switch (up) {
            case TYPE_FULL_SUMMARY, TYPE_DEMOGRAPHICS_ONLY, TYPE_CHANGES_ONLY, TYPE_TEMPORARY_RESIDENCY -> up;
            default -> throw BlueMoonException.badRequest(
                    "Loại báo cáo '" + raw + "' không hợp lệ. Hỗ trợ: FULL_SUMMARY, DEMOGRAPHICS_ONLY, CHANGES_ONLY, TEMPORARY_RESIDENCY");
        };
    }

    static String normalizeFormat(String raw) {
        if (raw == null || raw.isBlank()) {
            return FORMAT_XLSX;
        }
        String up = raw.trim().toUpperCase(Locale.ROOT);
        return switch (up) {
            case "XLSX", "EXCEL" -> FORMAT_XLSX;
            case "PDF" -> FORMAT_PDF;
            default -> throw BlueMoonException.badRequest(
                    "Định dạng xuất '" + raw + "' không hợp lệ: chỉ hỗ trợ XLSX (Excel) hoặc PDF");
        };
    }

    private record TemplateResolution(String appliedTemplate, boolean fallback, String notice) {}

    /**
     * UC-REP-004 bước 3.1 & LC1:
     * - GENERAL: Mẫu chung nội bộ BQT (che số CCCD dạng ****1234 và ẩn quê quán/SĐT không thuộc mẫu).
     * - AUTHORITY (hoặc AUTHORITY_CT01): Biểu mẫu cung cấp cơ quan chức năng (hiển thị đầy đủ CCCD, quê quán, cư trú).
     * - Mã biểu mẫu khác chưa cấu hình: thông báo và tự động dùng Mẫu chung (GENERAL).
     */
    static TemplateResolution resolveTemplate(String rawTemplate) {
        if (rawTemplate == null || rawTemplate.isBlank()) {
            return new TemplateResolution(TEMPLATE_GENERAL, false, null);
        }
        String up = rawTemplate.trim().toUpperCase(Locale.ROOT);
        if (TEMPLATE_GENERAL.equals(up) || "DEFAULT".equals(up)) {
            return new TemplateResolution(TEMPLATE_GENERAL, false, null);
        }
        if (TEMPLATE_AUTHORITY.equals(up) || "AUTHORITY_CT01".equals(up)) {
            return new TemplateResolution(TEMPLATE_AUTHORITY, false, null);
        }
        return new TemplateResolution(
                TEMPLATE_GENERAL,
                true,
                "Biểu mẫu '" + rawTemplate.trim() + "' chưa được cấu hình, hệ thống tự động áp dụng Mẫu chung (GENERAL)"
        );
    }

    private AgeThresholdInfo resolveAgeThresholds(Integer childOverride, Integer workingMinOverride, Integer workingMaxOverride) {
        int childMax = childOverride != null ? childOverride : defaultChildMaxAge;
        int workMin = workingMinOverride != null ? workingMinOverride : defaultWorkingMinAge;
        int workMax = workingMaxOverride != null ? workingMaxOverride : defaultWorkingMaxAge;

        if (childMax < 0 || workMin < 0 || workMax < workMin || childMax >= workMin) {
            throw BlueMoonException.badRequest(
                    "Ngưỡng độ tuổi không hợp lệ: yêu cầu 0 <= childMaxAge < workingMinAge <= workingMaxAge");
        }
        return AgeThresholdInfo.builder()
                .childMaxAge(childMax)
                .workingMinAge(workMin)
                .workingMaxAge(workMax)
                .build();
    }

    private static int computeAge(LocalDate dob, LocalDate refDate) {
        if (dob == null || refDate == null || dob.isAfter(refDate)) {
            return 0;
        }
        return (int) ChronoUnit.YEARS.between(dob, refDate);
    }

    private static boolean shouldIncludeResidentRow(String reportType, String residenceType) {
        if (TYPE_CHANGES_ONLY.equals(reportType)) {
            return false;
        }
        if (TYPE_TEMPORARY_RESIDENCY.equals(reportType)) {
            return "TEMPORARY_RESIDENCE".equals(residenceType) || "TEMPORARY_ABSENCE".equals(residenceType);
        }
        return true;
    }

    private static boolean shouldIncludeChanges(String reportType) {
        return TYPE_FULL_SUMMARY.equals(reportType)
                || TYPE_CHANGES_ONLY.equals(reportType)
                || TYPE_TEMPORARY_RESIDENCY.equals(reportType);
    }

    private static ChangeSummary summarizeChanges(List<ResidentChangeEventItem> changes) {
        int movedIn = 0;
        int movedOut = 0;
        int deceased = 0;
        int transferred = 0;
        int headChanged = 0;
        int tempRes = 0;
        int tempAbs = 0;
        int updated = 0;

        for (ResidentChangeEventItem c : changes) {
            String ev = c.eventType() == null ? "" : c.eventType().toUpperCase(Locale.ROOT);
            switch (ev) {
                case "HOUSEHOLD_CREATED", "RESIDENT_ADDED" -> movedIn++;
                case "RESIDENT_MOVED_OUT" -> movedOut++;
                case "RESIDENT_DECEASED" -> deceased++;
                case "RESIDENT_TRANSFERRED" -> transferred++;
                case "HEAD_CHANGED", "HEAD_VACATED", "HOUSEHOLD_HEAD_CHANGED" -> headChanged++;
                case "TEMP_RESIDENCE_RECORDED", "TEMP_RESIDENCE_EXTENDED", "TEMP_RESIDENCE_ENDED" -> tempRes++;
                case "TEMP_ABSENCE_RECORDED", "TEMP_ABSENCE_EXTENDED", "TEMP_ABSENCE_RETURNED" -> tempAbs++;
                case "RESIDENT_UPDATED" -> updated++;
                default -> { }
            }
        }

        List<String> parts = new ArrayList<>();
        parts.add(movedIn + " chuyển đến");
        parts.add(movedOut + " chuyển đi");
        if (deceased > 0) parts.add(deceased + " qua đời");
        if (transferred > 0) parts.add(transferred + " chuyển hộ");
        if (headChanged > 0) parts.add(headChanged + " đổi chủ hộ");
        if (tempRes > 0) parts.add(tempRes + " tạm trú");
        if (tempAbs > 0) parts.add(tempAbs + " tạm vắng");

        return ChangeSummary.builder()
                .totalEvents(changes.size())
                .movedInCount(movedIn)
                .movedOutCount(movedOut)
                .deceasedCount(deceased)
                .transferredCount(transferred)
                .headChangedCount(headChanged)
                .temporaryResidenceCount(tempRes)
                .temporaryAbsenceCount(tempAbs)
                .profileUpdatedCount(updated)
                .summaryText(String.join(", ", parts))
                .build();
    }

    private static MonthlyChangeItem toChangeItem(ResidentChangeEventItem c, boolean includeFullNid) {
        String nid = includeFullNid
                ? (c.fullNationalId() != null ? c.fullNationalId() : c.maskedNationalId())
                : c.maskedNationalId();
        return MonthlyChangeItem.builder()
                .historyId(c.historyId())
                .occurredOn(c.occurredOn())
                .eventType(c.eventType())
                .eventTypeLabel(eventTypeLabel(c.eventType()))
                .residentId(c.residentId())
                .residentName(c.residentName())
                .nationalId(nid)
                .householdId(c.householdId())
                .householdCode(c.householdCode())
                .unitCode(c.unitCode())
                .oldValue(c.oldValue())
                .newValue(c.newValue())
                .recordedBy(c.recordedBy())
                .build();
    }

    private byte[] buildXlsxBytes(ResidentMonthlyReportResponse report,
                                  MonthlyResidencySnapshot snapshot,
                                  TemplateResolution tpl,
                                  boolean includeFullSensitive,
                                  String actorUsername) {
        List<String> headers = includeFullSensitive
                ? List.of("STT / Hạng mục", "Căn hộ", "Mã hộ", "Họ và tên", "Ngày sinh", "Tuổi",
                          "Giới tính", "CCCD/CMND", "Quê quán", "Quan hệ chủ hộ", "Loại cư trú", "Ghi chú / Sự kiện")
                : List.of("STT / Hạng mục", "Căn hộ", "Mã hộ", "Họ và tên", "Năm sinh", "Nhóm tuổi",
                          "Giới tính", "CCCD (che)", "Quan hệ chủ hộ", "Loại cư trú", "Chi tiết");

        List<List<String>> rows = new ArrayList<>();
        rows.add(padRow(headers.size(), "BÁO CÁO TỔNG HỢP NHÂN KHẨU VÀ BIẾN ĐỘNG THÁNG " + report.getPeriodDisplay(),
                report.getReportTypeLabel(), "Biểu mẫu: " + templateLabel(tpl.appliedTemplate()),
                "Người lập: " + (actorUsername != null ? actorUsername : "")));
        if (tpl.fallback() && tpl.notice() != null) {
            rows.add(padRow(headers.size(), "GHI CHÚ BIỂU MẪU", tpl.notice()));
        }
        rows.add(padRow(headers.size(), "1. TỔNG QUAN CHỈ TIÊU TRONG KỲ",
                "Căn hộ (Đang ở / Trống / Tổng): " + report.getOccupiedUnits() + " / " + report.getVacantUnits() + " / " + report.getTotalActiveUnits(),
                "Tổng hộ đang cư trú: " + report.getTotalActiveHouseholds()
                        + " (Mới: " + report.getNewHouseholdsInMonth() + ", Kết thúc: " + report.getEndedHouseholdsInMonth() + ")",
                "Tổng nhân khẩu: " + report.getTotalResidents()));
        rows.add(padRow(headers.size(), "Cơ cấu giới tính & độ tuổi",
                "Nam / Nữ / Khác: " + report.getMaleCount() + " / " + report.getFemaleCount() + " / " + report.getOtherGenderCount(),
                "Trẻ em / Lao động / Cao tuổi: " + report.getChildrenCount() + " / " + report.getWorkingAgeCount() + " / " + report.getSeniorCount(),
                "Thường trú / Tạm trú / Tạm vắng: " + report.getPermanentResidenceCount()
                        + " / " + report.getTemporaryResidenceCount() + " / " + report.getTemporaryAbsenceCount()));
        rows.add(padRow(headers.size(), "Tổng hợp biến động tháng", report.getChangeSummary().getSummaryText()));
        rows.add(padRow(headers.size(), ""));

        Map<Long, ResidentSnapshotItem> rawResMap = new HashMap<>();
        if (snapshot.activeResidents() != null) {
            for (ResidentSnapshotItem item : snapshot.activeResidents()) {
                rawResMap.put(item.residentId(), item);
            }
        }

        if (!TYPE_CHANGES_ONLY.equals(report.getReportType())) {
            rows.add(padRow(headers.size(), "2. DANH SÁCH NHÂN KHẨU TRONG KỲ (" + report.getResidents().size() + " người)"));
            int idx = 1;
            for (ResidentReportItem r : report.getResidents()) {
                ResidentSnapshotItem raw = rawResMap.get(r.getResidentId());
                if (includeFullSensitive) {
                    rows.add(List.of(
                            String.valueOf(idx++),
                            nullToEmpty(r.getUnitCode()),
                            nullToEmpty(r.getHouseholdCode()),
                            nullToEmpty(r.getFullName()),
                            formatDmy(r.getDateOfBirth()),
                            String.valueOf(r.getAge()),
                            nullToEmpty(r.getGenderLabel()),
                            raw != null && raw.fullNationalId() != null ? raw.fullNationalId() : "",
                            raw != null ? nullToEmpty(raw.hometown()) : "",
                            nullToEmpty(r.getRelationshipToHead()),
                            nullToEmpty(r.getResidenceTypeLabel()),
                            r.getJoinedOn() != null ? "Vào hộ: " + formatDmy(r.getJoinedOn()) : ""
                    ));
                } else {
                    // UC-REP-004 LC1: Che bớt dữ liệu cá nhân không thuộc Mẫu chung (chỉ hiện năm sinh & CCCD che ****1234)
                    rows.add(List.of(
                            String.valueOf(idx++),
                            nullToEmpty(r.getUnitCode()),
                            nullToEmpty(r.getHouseholdCode()),
                            nullToEmpty(r.getFullName()),
                            r.getDateOfBirth() != null ? String.valueOf(r.getDateOfBirth().getYear()) : "",
                            nullToEmpty(r.getAgeGroup()),
                            nullToEmpty(r.getGenderLabel()),
                            raw != null ? nullToEmpty(raw.maskedNationalId()) : "",
                            nullToEmpty(r.getRelationshipToHead()),
                            nullToEmpty(r.getResidenceTypeLabel()),
                            r.isHead() ? "Chủ hộ" : ""
                    ));
                }
            }
            rows.add(padRow(headers.size(), ""));
        }

        if (shouldIncludeChanges(report.getReportType())) {
            List<ResidentChangeEventItem> rawChanges = snapshot.monthlyChanges() != null ? snapshot.monthlyChanges() : List.of();
            rows.add(padRow(headers.size(), "3. DANH SÁCH BIẾN ĐỘNG TRONG THÁNG (" + rawChanges.size() + " sự kiện)"));
            int idx = 1;
            for (ResidentChangeEventItem c : rawChanges) {
                String nid = includeFullSensitive
                        ? nullToEmpty(c.fullNationalId())
                        : nullToEmpty(c.maskedNationalId());
                if (includeFullSensitive) {
                    rows.add(List.of(
                            "BD-" + idx++,
                            nullToEmpty(c.unitCode()),
                            nullToEmpty(c.householdCode()),
                            nullToEmpty(c.residentName()),
                            formatDmy(c.occurredOn()),
                            "",
                            "",
                            nid,
                            "",
                            eventTypeLabel(c.eventType()),
                            nullToEmpty(c.recordedBy()),
                            nullToEmpty(c.newValue())
                    ));
                } else {
                    rows.add(List.of(
                            "BD-" + idx++,
                            nullToEmpty(c.unitCode()),
                            nullToEmpty(c.householdCode()),
                            nullToEmpty(c.residentName()),
                            formatDmy(c.occurredOn()),
                            "",
                            "",
                            nid,
                            eventTypeLabel(c.eventType()),
                            nullToEmpty(c.recordedBy()),
                            nullToEmpty(c.newValue())
                    ));
                }
            }
        }

        return SimpleXlsxExporter.exportSheet("BaoCao_" + report.getPeriod(), headers, rows);
    }

    private byte[] buildPdfBytes(ResidentMonthlyReportResponse report,
                                 MonthlyResidencySnapshot snapshot,
                                 TemplateResolution tpl,
                                 boolean includeFullSensitive,
                                 String actorUsername) {
        SimplePdfWriter pdf = new SimplePdfWriter();
        pdf.paragraph("BAN QUẢN TRỊ CHUNG CƯ BLUEMOON", 12, true, 1);
        pdf.paragraph("BÁO CÁO TỔNG HỢP NHÂN KHẨU & BIẾN ĐỘNG THÁNG " + report.getPeriodDisplay(), 13, true, 1);
        pdf.hr();
        pdf.paragraph("Kỳ báo cáo: " + report.getPeriodDisplay()
                + " (" + formatDmy(report.getPeriodStart()) + " – " + formatDmy(report.getPeriodEnd()) + ")"
                + "  |  Loại: " + report.getReportTypeLabel(), 9.5f, false, 0);
        pdf.paragraph("Biểu mẫu: " + templateLabel(tpl.appliedTemplate())
                + "  |  Người xuất: " + nullToEmpty(actorUsername), 9.5f, false, 0);
        if (tpl.fallback() && tpl.notice() != null) {
            pdf.paragraph("Lưu ý: " + tpl.notice(), 9f, false, 0);
        }
        pdf.space(6);

        // Phần 1: Bảng chỉ tiêu tổng hợp
        pdf.paragraph("1. CHỈ TIÊU TỔNG HỢP NHÂN KHẨU & CƯ TRÚ", 10.5f, true, 0);
        pdf.space(3);
        float[] sumW = {135f, 245f, 135f};
        boolean[] sumRight = {false, false, true};
        pdf.row(sumW, new String[]{"Nhóm chỉ tiêu", "Chi tiết", "Số lượng / Giá trị"}, sumRight, true, true, 8.5f);
        String[][] sumRows = {
                {"Căn hộ", "Đang có người ở / Trống / Tổng căn hoạt động",
                        report.getOccupiedUnits() + " / " + report.getVacantUnits() + " / " + report.getTotalActiveUnits()},
                {"Hộ gia đình", "Tổng hộ đang ở (Mới trong tháng / Kết thúc)",
                        report.getTotalActiveHouseholds() + " (+" + report.getNewHouseholdsInMonth()
                                + " / -" + report.getEndedHouseholdsInMonth() + ")"},
                {"Nhân khẩu & Giới tính", "Tổng nhân khẩu (Nam / Nữ / Khác)",
                        report.getTotalResidents() + " (" + report.getMaleCount() + " / "
                                + report.getFemaleCount() + " / " + report.getOtherGenderCount() + ")"},
                {"Cơ cấu độ tuổi (LC1)",
                        "Trẻ em (≤" + report.getAgeThresholds().getChildMaxAge()
                                + ") / Lao động (" + report.getAgeThresholds().getWorkingMinAge()
                                + "–" + report.getAgeThresholds().getWorkingMaxAge() + ") / Cao tuổi",
                        report.getChildrenCount() + " / " + report.getWorkingAgeCount() + " / " + report.getSeniorCount()},
                {"Phân loại cư trú", "Thường trú / Tạm trú / Tạm vắng",
                        report.getPermanentResidenceCount() + " / "
                                + report.getTemporaryResidenceCount() + " / " + report.getTemporaryAbsenceCount()},
                {"Biến động trong tháng", report.getChangeSummary().getSummaryText(),
                        report.getChangeSummary().getTotalEvents() + " sự kiện"}
        };
        for (String[] row : sumRows) {
            pdf.row(sumW, row, sumRight, false, false, 8.5f);
        }

        Map<Long, ResidentSnapshotItem> rawResMap = new HashMap<>();
        if (snapshot.activeResidents() != null) {
            for (ResidentSnapshotItem item : snapshot.activeResidents()) {
                rawResMap.put(item.residentId(), item);
            }
        }

        // Phần 2: Danh sách nhân khẩu
        if (!TYPE_CHANGES_ONLY.equals(report.getReportType())) {
            pdf.space(8);
            if (pdf.remaining() < 70) pdf.newPage();
            pdf.paragraph("2. DANH SÁCH NHÂN KHẨU TRONG KỲ (" + report.getResidents().size() + " người)", 10.5f, true, 0);
            pdf.space(3);
            float[] resW = {25f, 45f, 65f, 115f, 55f, 35f, 68f, 52f, 55f};
            boolean[] resRight = {true, false, false, false, false, false, false, false, false};
            String[] resHeads = {"STT", "Căn hộ", "Mã hộ", "Họ và tên",
                    includeFullSensitive ? "Ngày sinh" : "Năm sinh",
                    "GT", includeFullSensitive ? "CCCD/CMND" : "CCCD (che)", "Quan hệ", "Cư trú"};
            pdf.row(resW, resHeads, resRight, true, true, 7.5f);

            if (report.getResidents().isEmpty()) {
                pdf.paragraph("Không có nhân khẩu trong kỳ đã chọn.", 9f, false, 0);
            } else {
                int idx = 1;
                for (ResidentReportItem r : report.getResidents()) {
                    if (pdf.remaining() < 36) {
                        pdf.newPage();
                        pdf.row(resW, resHeads, resRight, true, true, 7.5f);
                    }
                    ResidentSnapshotItem raw = rawResMap.get(r.getResidentId());
                    String dobCol = includeFullSensitive
                            ? formatDmy(r.getDateOfBirth())
                            : (r.getDateOfBirth() != null ? String.valueOf(r.getDateOfBirth().getYear()) : "");
                    String nidCol = raw == null ? "" : nullToEmpty(includeFullSensitive ? raw.fullNationalId() : raw.maskedNationalId());
                    pdf.row(resW, new String[]{
                            String.valueOf(idx++),
                            nullToEmpty(r.getUnitCode()),
                            nullToEmpty(r.getHouseholdCode()),
                            nullToEmpty(r.getFullName()),
                            dobCol,
                            nullToEmpty(r.getGenderLabel()),
                            nidCol,
                            nullToEmpty(r.getRelationshipToHead()),
                            nullToEmpty(r.getResidenceTypeLabel())
                    }, resRight, false, false, 7.5f);
                }
            }
        }

        // Phần 3: Danh sách biến động tháng
        if (shouldIncludeChanges(report.getReportType())) {
            List<ResidentChangeEventItem> rawChanges = snapshot.monthlyChanges() != null ? snapshot.monthlyChanges() : List.of();
            pdf.space(8);
            if (pdf.remaining() < 70) pdf.newPage();
            pdf.paragraph("3. DANH SÁCH BIẾN ĐỘNG TRONG THÁNG (" + rawChanges.size() + " sự kiện)", 10.5f, true, 0);
            pdf.space(3);
            float[] chgW = {25f, 58f, 110f, 110f, 68f, 44f, 52f, 48f};
            boolean[] chgRight = {true, false, false, false, false, false, false, false};
            String[] chgHeads = {"STT", "Ngày HL", "Sự kiện", "Nhân khẩu", "CCCD", "Căn hộ", "Mã hộ", "Người ghi"};
            pdf.row(chgW, chgHeads, chgRight, true, true, 7.5f);

            if (rawChanges.isEmpty()) {
                pdf.paragraph("Không có biến động nhân khẩu trong tháng đã chọn.", 9f, false, 0);
            } else {
                int idx = 1;
                for (ResidentChangeEventItem c : rawChanges) {
                    if (pdf.remaining() < 36) {
                        pdf.newPage();
                        pdf.row(chgW, chgHeads, chgRight, true, true, 7.5f);
                    }
                    String nid = nullToEmpty(includeFullSensitive ? c.fullNationalId() : c.maskedNationalId());
                    pdf.row(chgW, new String[]{
                            String.valueOf(idx++),
                            formatDmy(c.occurredOn()),
                            eventTypeLabel(c.eventType()),
                            nullToEmpty(c.residentName()),
                            nid,
                            nullToEmpty(c.unitCode()),
                            nullToEmpty(c.householdCode()),
                            nullToEmpty(c.recordedBy())
                    }, chgRight, false, false, 7.5f);
                }
            }
        }

        return pdf.toBytes();
    }

    private void checkSla(long startNs, YearMonth ym, String reportType, List<String> warnings) {
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        if (elapsedMs > slaThresholdMs) {
            log.warn("[REP-SLA] Báo cáo nhân khẩu kỳ {} (type={}) mất {} ms (> {} ms)",
                    ym, reportType, elapsedMs, slaThresholdMs);
            warnings.add("Thời gian tổng hợp vượt ngưỡng mục tiêu 5 giây; vui lòng thu hẹp phạm vi báo cáo nếu cần.");
        }
    }

    private static List<String> padRow(int size, String... values) {
        List<String> row = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            row.add(i < values.length && values[i] != null ? values[i] : "");
        }
        return row;
    }

    private static String formatDmy(LocalDate d) {
        return d == null ? "" : d.format(DMY_FMT);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    static String reportTypeLabel(String type) {
        return switch (type) {
            case TYPE_DEMOGRAPHICS_ONLY -> "Tổng hợp nhân khẩu & cơ cấu độ tuổi";
            case TYPE_CHANGES_ONLY -> "Báo cáo biến động nhân khẩu trong tháng";
            case TYPE_TEMPORARY_RESIDENCY -> "Tổng hợp tạm trú / tạm vắng trong kỳ";
            default -> "Tổng hợp nhân khẩu và biến động tháng";
        };
    }

    static String templateLabel(String tpl) {
        return TEMPLATE_AUTHORITY.equals(tpl)
                ? "Biểu mẫu cơ quan chức năng (AUTHORITY)"
                : "Mẫu chung nội bộ BQT (GENERAL - che dữ liệu nhạy cảm)";
    }

    static String genderLabel(String gender) {
        if (gender == null) return "";
        return switch (gender) {
            case "MALE" -> "Nam";
            case "FEMALE" -> "Nữ";
            default -> "Khác";
        };
    }

    static String residenceTypeLabel(String rt) {
        if (rt == null) return "";
        return switch (rt) {
            case "TEMPORARY_RESIDENCE" -> "Tạm trú";
            case "TEMPORARY_ABSENCE" -> "Tạm vắng";
            default -> "Thường trú";
        };
    }

    static String eventTypeLabel(String code) {
        if (code == null) return "";
        return switch (code.toUpperCase(Locale.ROOT)) {
            case "HOUSEHOLD_CREATED" -> "Lập hộ mới (chuyển đến)";
            case "RESIDENT_ADDED" -> "Thêm nhân khẩu (chuyển đến)";
            case "RESIDENT_UPDATED" -> "Cập nhật hồ sơ";
            case "RESIDENT_MOVED_OUT" -> "Chuyển đi";
            case "RESIDENT_DECEASED" -> "Qua đời";
            case "RESIDENT_TRANSFERRED" -> "Chuyển hộ nội bộ";
            case "HEAD_CHANGED", "HOUSEHOLD_HEAD_CHANGED" -> "Thay đổi chủ hộ";
            case "HEAD_VACATED" -> "Kết thúc vai trò chủ hộ";
            case "TEMP_RESIDENCE_RECORDED" -> "Đăng ký tạm trú";
            case "TEMP_RESIDENCE_EXTENDED" -> "Gia hạn tạm trú";
            case "TEMP_RESIDENCE_ENDED" -> "Kết thúc tạm trú";
            case "TEMP_ABSENCE_RECORDED" -> "Đăng ký tạm vắng";
            case "TEMP_ABSENCE_EXTENDED" -> "Gia hạn tạm vắng";
            case "TEMP_ABSENCE_RETURNED" -> "Trở về sau tạm vắng";
            default -> code;
        };
    }
}
