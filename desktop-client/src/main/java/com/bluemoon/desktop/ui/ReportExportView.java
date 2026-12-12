package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.FormDialog.Option;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Màn hình Xuất dữ liệu báo cáo theo biểu mẫu Excel / PDF – UC-REP-004 (WBS 3.5.3).
 * Danh mục báo cáo lấy từ Backend theo vai trò; ô lọc hiển thị theo tham số mà từng báo cáo hỗ trợ.
 */
public class ReportExportView extends BorderPane {

    private final Session session;

    private final ComboBox<Option> reportBox = new ComboBox<>();
    private final ComboBox<Option> templateBox = new ComboBox<>();
    private final ComboBox<Option> formatBox = new ComboBox<>();
    private final ComboBox<Option> periodBox = new ComboBox<>();
    private final ComboBox<Option> statusBox = new ComboBox<>();
    private final TextField monthPeriodField = new TextField();
    private final Label periodLabel = new Label("Kỳ thu:");
    private final Label statusLabel = new Label("Trạng thái:");
    private final Label monthPeriodLabel = new Label("Kỳ tháng:");
    private final Label emptyHint = new Label();
    private final Map<String, JsonNode> catalog = new LinkedHashMap<>();

    public ReportExportView(Session session) {
        this.session = session;

        reportBox.setPrefWidth(320);
        templateBox.setPrefWidth(320);
        periodBox.setPrefWidth(320);
        formatBox.getItems().addAll(new Option("PDF", "PDF"), new Option("EXCEL", "Excel (.xlsx)"));
        formatBox.getSelectionModel().selectFirst();
        statusBox.getItems().addAll(new Option(null, "Mọi trạng thái"), new Option("PAID", "Đã đóng"),
                new Option("PARTIAL", "Còn thiếu"), new Option("UNPAID", "Chưa đóng"));
        statusBox.getSelectionModel().selectFirst();
        periodBox.getItems().add(new Option(null, "Tất cả kỳ thu"));
        periodBox.getSelectionModel().selectFirst();

        LocalDate today = LocalDate.now();
        monthPeriodField.setText(String.format("%02d/%04d", today.getMonthValue(), today.getYear()));
        monthPeriodField.setPromptText("MM/YYYY hoặc YYYY-MM");
        monthPeriodField.setPrefWidth(160);

        reportBox.setOnAction(e -> onReportChanged());

        Button export = new Button("Xuất báo cáo");
        export.setDefaultButton(true);
        export.setOnAction(e -> doExport());

        Label hint = new Label("Chọn báo cáo, biểu mẫu và định dạng. Danh mục báo cáo hiển thị theo vai trò: "
                + Ui.roleLabel(session.role()) + ".");
        hint.setStyle("-fx-text-fill: #64748b;");
        emptyHint.setStyle("-fx-text-fill: #b45309;");

        VBox box = new VBox(10, hint,
                row(new Label("Báo cáo:"), reportBox),
                row(new Label("Biểu mẫu:"), templateBox),
                row(new Label("Định dạng:"), formatBox),
                row(periodLabel, periodBox),
                row(statusLabel, statusBox),
                row(monthPeriodLabel, monthPeriodField),
                export, emptyHint);
        box.setPadding(new Insets(16));
        setCenter(box);

        loadCatalog();
        loadPeriodsIfAllowed();
    }

    private HBox row(Label label, javafx.scene.Node field) {
        label.setMinWidth(90);
        return new HBox(8, label, field);
    }

    private void loadCatalog() {
        Ui.async(() -> session.api().get("/api/v1/rep/exports/catalog", Map.of()), data -> {
            catalog.clear();
            reportBox.getItems().clear();
            for (JsonNode r : Ui.list(data)) {
                catalog.put(r.path("type").asText(), r);
                reportBox.getItems().add(new Option(r.path("type").asText(), r.path("displayName").asText()));
            }
            if (reportBox.getItems().isEmpty()) {
                emptyHint.setText("Vai trò của bạn hiện chưa có báo cáo nào để xuất.");
            } else {
                reportBox.getSelectionModel().selectFirst();
                onReportChanged();
            }
        });
    }

    /** Chỉ kế toán / quản trị mới gọi được API kỳ thu; vai trò khác bỏ qua. */
    private void loadPeriodsIfAllowed() {
        if (!(session.isAdmin() || session.isAccountant())) return;
        Ui.async(() -> session.api().get("/api/v1/fin/collection-periods", Map.of("page", 0, "size", 100)), page -> {
            for (JsonNode p : Ui.list(page.path("content"))) {
                periodBox.getItems().add(new Option(p.path("id").asLong(),
                        p.path("code").asText() + " - " + p.path("name").asText()));
            }
        });
    }

    private void onReportChanged() {
        Option sel = reportBox.getValue();
        templateBox.getItems().clear();
        if (sel == null) return;
        JsonNode entry = catalog.get((String) sel.value());
        for (JsonNode t : Ui.list(entry.path("templates"))) {
            templateBox.getItems().add(new Option(t.path("code").asText(), t.path("name").asText()));
        }
        templateBox.getSelectionModel().selectFirst();

        boolean hasPeriod = false, hasStatus = false, hasMonthPeriod = false;
        for (JsonNode k : entry.path("paramKeys")) {
            if ("collectionPeriodId".equals(k.asText())) hasPeriod = true;
            if ("status".equals(k.asText())) hasStatus = true;
            if ("period".equals(k.asText())) hasMonthPeriod = true;
        }
        periodLabel.setVisible(hasPeriod);
        periodLabel.setManaged(hasPeriod);
        periodBox.getParent().setVisible(hasPeriod);
        periodBox.getParent().setManaged(hasPeriod);
        statusBox.getParent().setVisible(hasStatus);
        statusBox.getParent().setManaged(hasStatus);
        monthPeriodField.getParent().setVisible(hasMonthPeriod);
        monthPeriodField.getParent().setManaged(hasMonthPeriod);
    }

    private void doExport() {
        if (reportBox.getValue() == null) {
            Ui.error("Vui lòng chọn báo cáo cần xuất");
            return;
        }
        String format = (String) formatBox.getValue().value();
        String ext = "PDF".equals(format) ? ".pdf" : ".xlsx";
        FileChooser fc = new FileChooser();
        fc.setTitle("Lưu báo cáo");
        fc.setInitialFileName("bao-cao" + ext);
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "PDF".equals(format) ? "PDF (*.pdf)" : "Excel (*.xlsx)", "*" + ext));
        File file = fc.showSaveDialog(getScene().getWindow());
        if (file == null) return;

        Map<String, Object> q = new LinkedHashMap<>();
        q.put("reportType", reportBox.getValue().value());
        q.put("format", format);
        if (templateBox.getValue() != null) q.put("templateCode", templateBox.getValue().value());
        if (periodBox.getParent().isVisible() && periodBox.getValue() != null && periodBox.getValue().value() != null) {
            q.put("collectionPeriodId", periodBox.getValue().value());
        }
        if (statusBox.getParent().isVisible() && statusBox.getValue() != null && statusBox.getValue().value() != null) {
            q.put("status", statusBox.getValue().value());
        }
        if (monthPeriodField.getParent().isVisible() && !monthPeriodField.getText().isBlank()) {
            q.put("period", monthPeriodField.getText().trim());
        }
        Ui.async(() -> session.api().download("/api/v1/rep/exports", q), bytes -> {
            try {
                Files.write(file.toPath(), bytes);
                Ui.info("Đã xuất báo cáo: " + file.getAbsolutePath());
            } catch (Exception ex) {
                Ui.error("Không ghi được tệp: " + ex.getMessage());
            }
        });
    }
}
