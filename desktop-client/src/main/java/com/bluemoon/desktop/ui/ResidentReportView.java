package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.FormDialog.Option;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Màn hình Báo cáo tổng hợp nhân khẩu & biến động theo tháng (UC-REP-003, WBS 3.5.2)
 * và Xuất báo cáo theo biểu mẫu Excel / PDF (UC-REP-004).
 * Hiển thị cho RESIDENT_MANAGER và ADMIN.
 */
public class ResidentReportView extends BorderPane {

    private static final List<Option> REPORT_TYPES = List.of(
            new Option("FULL_SUMMARY", "Tổng hợp nhân khẩu & biến động"),
            new Option("DEMOGRAPHICS_ONLY", "Cơ cấu nhân khẩu & độ tuổi"),
            new Option("CHANGES_ONLY", "Biến động nhân khẩu trong tháng"),
            new Option("TEMPORARY_RESIDENCY", "Tạm trú / tạm vắng trong kỳ")
    );

    private static final List<Option> TEMPLATES = List.of(
            new Option("GENERAL", "Mẫu chung BQT (che CCCD)"),
            new Option("AUTHORITY", "Mẫu cơ quan chức năng (đầy đủ)")
    );

    private final Session session;
    private final ComboBox<Option> reportTypeBox = new ComboBox<>();
    private final TextField periodInput = new TextField();
    private final TextField childMaxInput = new TextField("15");
    private final TextField workMinInput = new TextField("16");
    private final TextField workMaxInput = new TextField("60");
    private final ComboBox<Option> templateBox = new ComboBox<>();

    private final Label kpiHouseholds = new Label("-");
    private final Label kpiHouseholdsSub = new Label("Căn hộ đang ở / trống: -");
    private final Label kpiDemographics = new Label("-");
    private final Label kpiDemographicsSub = new Label("Nam / Nữ / Khác: -");
    private final Label kpiAgeGroups = new Label("-");
    private final Label kpiAgeGroupsSub = new Label("Trẻ em / Lao động / Cao tuổi");
    private final Label kpiChanges = new Label("-");
    private final Label kpiChangesSub = new Label("Thường trú / Tạm trú / Tạm vắng: -");
    private final Label noticeBanner = new Label();

    private final TableView<JsonNode> residentsTable = new TableView<>();
    private final TableView<JsonNode> changesTable = new TableView<>();

    public ResidentReportView(Session session) {
        this.session = session;

        reportTypeBox.getItems().addAll(REPORT_TYPES);
        reportTypeBox.getSelectionModel().selectFirst();

        LocalDate now = LocalDate.now();
        periodInput.setText(String.format("%02d/%04d", now.getMonthValue(), now.getYear()));
        periodInput.setPromptText("MM/YYYY hoặc YYYY-MM");
        periodInput.setPrefWidth(105);

        childMaxInput.setPrefWidth(48);
        workMinInput.setPrefWidth(48);
        workMaxInput.setPrefWidth(48);

        templateBox.getItems().addAll(TEMPLATES);
        templateBox.getSelectionModel().selectFirst();

        Button runBtn = new Button("Tổng hợp báo cáo");
        runBtn.setDefaultButton(true);
        runBtn.setOnAction(e -> loadReport());

        Button exportXlsxBtn = new Button("Xuất Excel (.xlsx)");
        exportXlsxBtn.setOnAction(e -> exportReport("XLSX"));

        Button exportPdfBtn = new Button("Xuất PDF (.pdf)");
        exportPdfBtn.setOnAction(e -> exportReport("PDF"));

        HBox row1 = new HBox(8,
                new Label("Loại:"), reportTypeBox,
                new Label("Kỳ (MM/YYYY):"), periodInput,
                new Label("Trẻ em ≤"), childMaxInput,
                new Label("Lao động:"), workMinInput, new Label("–"), workMaxInput,
                runBtn);
        row1.setAlignment(Pos.CENTER_LEFT);

        HBox row2 = new HBox(8,
                new Label("Biểu mẫu xuất (UC-REP-004):"), templateBox,
                exportXlsxBtn, exportPdfBtn);
        row2.setAlignment(Pos.CENTER_LEFT);

        noticeBanner.setVisible(false);
        noticeBanner.setManaged(false);
        noticeBanner.setWrapText(true);
        noticeBanner.setMaxWidth(Double.MAX_VALUE);
        noticeBanner.setPadding(new Insets(6, 10, 6, 10));
        noticeBanner.setStyle("-fx-background-color: #fffbeb; -fx-border-color: #fde68a; -fx-border-radius: 4; -fx-text-fill: #92400e;");

        HBox kpiBar = new HBox(10,
                buildKpiCard("Hộ gia đình đang ở", kpiHouseholds, kpiHouseholdsSub),
                buildKpiCard("Tổng nhân khẩu", kpiDemographics, kpiDemographicsSub),
                buildKpiCard("Cơ cấu độ tuổi (LC1)", kpiAgeGroups, kpiAgeGroupsSub),
                buildKpiCard("Biến động & Cư trú", kpiChanges, kpiChangesSub)
        );

        VBox topArea = new VBox(8, row1, row2, noticeBanner, kpiBar);
        topArea.setPadding(new Insets(12));
        setTop(topArea);

        configureTables();
        TabPane detailTabs = new TabPane(
                new Tab("Danh sách nhân khẩu trong kỳ", residentsTable),
                new Tab("Danh sách biến động trong tháng", changesTable)
        );
        detailTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        detailTabs.setPadding(new Insets(0, 12, 12, 12));
        setCenter(detailTabs);
    }

    private VBox buildKpiCard(String title, Label primary, Label secondary) {
        Label header = new Label(title);
        header.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748b; -fx-font-weight: bold;");
        primary.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #1e3a8a;");
        secondary.setStyle("-fx-font-size: 11px; -fx-text-fill: #475569;");
        VBox box = new VBox(3, header, primary, secondary);
        box.setPadding(new Insets(8, 12, 8, 12));
        box.setStyle("-fx-background-color: #f8fafc; -fx-border-color: #cbd5e1; -fx-border-radius: 6; -fx-background-radius: 6;");
        HBox.setHgrow(box, Priority.ALWAYS);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private void configureTables() {
        residentsTable.getColumns().setAll(List.of(
                Ui.col("Căn hộ", 80, Ui.text("unitCode")),
                Ui.col("Mã hộ", 100, Ui.text("householdCode")),
                Ui.col("Họ và tên", 165, Ui.text("fullName")),
                Ui.col("Ngày sinh", 95, Ui.date("dateOfBirth")),
                Ui.col("Tuổi", 55, Ui.text("age")),
                Ui.col("Nhóm tuổi", 135, Ui.text("ageGroup")),
                Ui.col("Giới tính", 75, Ui.text("genderLabel")),
                Ui.col("CCCD/CMND", 115, Ui.text("nationalId")),
                Ui.col("Quan hệ chủ hộ", 115, Ui.text("relationshipToHead")),
                Ui.col("Loại cư trú", 105, Ui.text("residenceTypeLabel")),
                Ui.col("Ngày vào hộ", 95, Ui.date("joinedOn"))
        ));
        residentsTable.setPlaceholder(new Label("Bấm \"Tổng hợp báo cáo\" để xem danh sách nhân khẩu trong kỳ"));

        changesTable.getColumns().setAll(List.of(
                Ui.col("Ngày hiệu lực", 95, Ui.date("occurredOn")),
                Ui.col("Sự kiện", 170, Ui.text("eventTypeLabel")),
                Ui.col("Nhân khẩu", 155, Ui.text("residentName")),
                Ui.col("CCCD/CMND", 115, Ui.text("nationalId")),
                Ui.col("Căn hộ", 80, Ui.text("unitCode")),
                Ui.col("Mã hộ", 100, Ui.text("householdCode")),
                Ui.col("Chi tiết mới", 235, Ui.text("newValue")),
                Ui.col("Người ghi", 105, Ui.text("recordedBy"))
        ));
        changesTable.setPlaceholder(new Label("Không có biến động nhân khẩu trong kỳ đã chọn"));
    }

    private Map<String, Object> buildReportQuery() {
        String p = periodInput.getText().trim();
        if (p.isEmpty()) {
            Ui.error("Vui lòng nhập kỳ báo cáo (ví dụ: 11/2026 hoặc 2026-11)");
            return null;
        }
        String cMax = childMaxInput.getText().trim();
        String wMin = workMinInput.getText().trim();
        String wMax = workMaxInput.getText().trim();
        if (!cMax.matches("\\d+") || !wMin.matches("\\d+") || !wMax.matches("\\d+")) {
            Ui.error("Ngưỡng độ tuổi phải là các số nguyên không âm");
            return null;
        }

        Map<String, Object> q = new LinkedHashMap<>();
        q.put("period", p);
        q.put("reportType", reportTypeBox.getValue() != null ? reportTypeBox.getValue().value() : "FULL_SUMMARY");
        q.put("childMaxAge", Integer.parseInt(cMax));
        q.put("workingMinAge", Integer.parseInt(wMin));
        q.put("workingMaxAge", Integer.parseInt(wMax));
        return q;
    }

    private void loadReport() {
        Map<String, Object> q = buildReportQuery();
        if (q == null) return;
        Ui.async(() -> session.api().get("/api/v1/rep/resident-reports", q), this::renderReport);
    }

    private void renderReport(JsonNode d) {
        int hh = d.path("totalActiveHouseholds").asInt(0);
        int newHh = d.path("newHouseholdsInMonth").asInt(0);
        int endHh = d.path("endedHouseholdsInMonth").asInt(0);
        kpiHouseholds.setText(hh + " hộ  (+" + newHh + " / -" + endHh + ")");
        kpiHouseholdsSub.setText("Căn hộ ở / trống / tổng: "
                + d.path("occupiedUnits").asInt(0) + " / "
                + d.path("vacantUnits").asInt(0) + " / "
                + d.path("totalActiveUnits").asInt(0));

        kpiDemographics.setText(d.path("totalResidents").asInt(0) + " nhân khẩu");
        kpiDemographicsSub.setText("Nam: " + d.path("maleCount").asInt(0)
                + "  |  Nữ: " + d.path("femaleCount").asInt(0)
                + "  |  Khác: " + d.path("otherGenderCount").asInt(0));

        kpiAgeGroups.setText(d.path("childrenCount").asInt(0) + " / "
                + d.path("workingAgeCount").asInt(0) + " / "
                + d.path("seniorCount").asInt(0));
        JsonNode th = d.path("ageThresholds");
        kpiAgeGroupsSub.setText("Trẻ ≤" + th.path("childMaxAge").asInt(15)
                + " | LĐ " + th.path("workingMinAge").asInt(16) + "–" + th.path("workingMaxAge").asInt(60)
                + " | Cao tuổi >" + th.path("workingMaxAge").asInt(60));

        JsonNode cs = d.path("changeSummary");
        kpiChanges.setText(cs.path("summaryText").asText("0 biến động"));
        kpiChangesSub.setText("Thường trú / Tạm trú / Tạm vắng: "
                + d.path("permanentResidenceCount").asInt(0) + " / "
                + d.path("temporaryResidenceCount").asInt(0) + " / "
                + d.path("temporaryAbsenceCount").asInt(0));

        String notice = d.path("notice").asText("");
        JsonNode warnings = d.path("warnings");
        StringBuilder bannerText = new StringBuilder();
        if (!notice.isBlank()) bannerText.append(notice);
        if (warnings.isArray()) {
            for (JsonNode w : warnings) {
                if (!bannerText.isEmpty()) bannerText.append(" | ");
                bannerText.append(w.asText());
            }
        }
        boolean showBanner = !bannerText.isEmpty();
        noticeBanner.setText(bannerText.toString());
        noticeBanner.setVisible(showBanner);
        noticeBanner.setManaged(showBanner);

        residentsTable.setItems(FXCollections.observableArrayList(Ui.list(d.path("residents"))));
        changesTable.setItems(FXCollections.observableArrayList(Ui.list(d.path("monthlyChanges"))));
    }

    private void exportReport(String format) {
        Map<String, Object> q = buildReportQuery();
        if (q == null) return;
        String tpl = templateBox.getValue() != null ? String.valueOf(templateBox.getValue().value()) : "GENERAL";
        q.put("template", tpl);
        q.put("format", format);

        boolean isPdf = "PDF".equalsIgnoreCase(format);
        String ext = isPdf ? "pdf" : "xlsx";
        String safePeriod = String.valueOf(q.get("period")).replace('/', '-');

        FileChooser fc = new FileChooser();
        fc.setTitle("Lưu báo cáo tổng hợp nhân khẩu (" + format + ")");
        fc.setInitialFileName("bao-cao-nhan-khau-" + safePeriod + "-" + tpl.toLowerCase(Locale.ROOT) + "." + ext);
        fc.getExtensionFilters().add(isPdf
                ? new FileChooser.ExtensionFilter("Tệp PDF (*.pdf)", "*.pdf")
                : new FileChooser.ExtensionFilter("Tệp Excel (*.xlsx)", "*.xlsx"));
        File target = fc.showSaveDialog(getScene().getWindow());
        if (target == null) return;

        Ui.async(() -> session.api().download("/api/v1/rep/resident-reports/export", q), bytes -> {
            try {
                Files.write(target.toPath(), bytes);
                Ui.info("Đã xuất báo cáo thành công (" + tpl + " / " + format + ") tới:\n" + target.getAbsolutePath());
            } catch (Exception ex) {
                Ui.error("Không ghi được tệp báo cáo: " + ex.getMessage());
            }
        });
    }
}
