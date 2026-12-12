package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.FormDialog.Option;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Màn hình Lịch sử biến động nhân khẩu – UC-HOM-008 (BR-HOM-012).
 * Chỉ hiển thị với vai trò RESIDENT_MANAGER (chỉ xem, không chỉnh sửa).
 */
final class HomHistoryPane extends BorderPane {

    private static final List<Option> SCOPE_OPTIONS = List.of(
            new Option("HOUSEHOLD", "Theo Hộ gia đình"),
            new Option("RESIDENT", "Theo Nhân khẩu")
    );

    private static final List<Option> EVENT_TYPES = List.of(
            new Option(null, "Tất cả sự kiện"),
            new Option("HOUSEHOLD_CREATED", "Tạo hộ gia đình"),
            new Option("RESIDENT_ADDED", "Thêm nhân khẩu"),
            new Option("RESIDENT_UPDATED", "Cập nhật nhân khẩu"),
            new Option("HEAD_CHANGED", "Thay đổi chủ hộ"),
            new Option("HEAD_VACATED", "Kết thúc vai trò chủ hộ"),
            new Option("RESIDENT_MOVED_OUT", "Chuyển đi"),
            new Option("RESIDENT_DECEASED", "Qua đời"),
            new Option("RESIDENT_TRANSFERRED", "Chuyển hộ"),
            new Option("TEMP_RESIDENCE_RECORDED", "Ghi nhận tạm trú"),
            new Option("TEMP_RESIDENCE_EXTENDED", "Gia hạn tạm trú"),
            new Option("TEMP_RESIDENCE_ENDED", "Kết thúc sớm tạm trú"),
            new Option("TEMP_ABSENCE_RECORDED", "Ghi nhận tạm vắng"),
            new Option("TEMP_ABSENCE_RETURNED", "Ghi nhận ngày về tạm vắng")
    );

    private final ComboBox<Option> scope = new ComboBox<>();
    private final TextField targetId = new TextField();
    private final DatePicker fromDate = new DatePicker();
    private final DatePicker toDate = new DatePicker();
    private final ComboBox<Option> eventType = new ComboBox<>();
    private final PagedPane pane;

    HomHistoryPane(Session session) {
        scope.getItems().addAll(SCOPE_OPTIONS);
        scope.getSelectionModel().selectFirst();

        targetId.setPromptText("ID hộ / nhân khẩu");
        targetId.setPrefWidth(125);

        fromDate.setPromptText("Từ ngày");
        fromDate.setPrefWidth(125);

        toDate.setPromptText("Đến ngày");
        toDate.setPrefWidth(125);

        eventType.getItems().addAll(EVENT_TYPES);
        eventType.getSelectionModel().selectFirst();

        this.pane = new PagedPane(List.of(
                Ui.col("Ngày hiệu lực", 100, Ui.date("occurredOn")),
                Ui.col("Sự kiện", 175, n -> eventLabel(n.path("eventType").asText(""))),
                Ui.col("Nhân khẩu", 155, Ui.text("residentName")),
                Ui.col("Hộ gia đình", 105, Ui.text("householdCode")),
                Ui.col("Giá trị cũ", 190, Ui.text("oldValue")),
                Ui.col("Giá trị mới", 210, Ui.text("newValue")),
                Ui.col("Người ghi nhận", 115, Ui.text("recordedBy"))
        ), page -> () -> session.api().get("/api/v1/hom/histories", buildQuery(page)));

        Button search = new Button("Tra cứu");
        search.setDefaultButton(true);
        search.setOnAction(e -> {
            if (!validateFilter()) return;
            pane.search();
        });

        Button detail = new Button("Chi tiết");
        detail.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel != null) showDetail(sel);
        });

        Button exportMonthly = new Button("Xuất biến động tháng (.xlsx)");
        exportMonthly.setOnAction(e -> exportMonthlyChanges(session));

        Label hint = new Label("Nhập ID hộ gia đình hoặc nhân khẩu (hoặc bấm 'Lịch sử biến động' từ tab Hộ gia đình / Nhân khẩu) để tra cứu.");
        hint.setStyle("-fx-text-fill: #64748b; -fx-font-size: 11px;");

        HBox bar = new HBox(8, scope, targetId, fromDate, toDate, eventType, search, new Separator(), detail, exportMonthly);
        pane.setToolbar(new VBox(6, bar, hint));
        pane.setPadding(new Insets(12));
        setCenter(pane);
    }

    void openForHousehold(long householdId) {
        scope.getSelectionModel().select(0);
        targetId.setText(String.valueOf(householdId));
        fromDate.setValue(null);
        toDate.setValue(null);
        eventType.getSelectionModel().selectFirst();
        pane.search();
    }

    void openForResident(long residentId) {
        scope.getSelectionModel().select(1);
        targetId.setText(String.valueOf(residentId));
        fromDate.setValue(null);
        toDate.setValue(null);
        eventType.getSelectionModel().selectFirst();
        pane.search();
    }

    private boolean validateFilter() {
        String rawId = targetId.getText().trim();
        if (rawId.isEmpty() || !rawId.matches("\\d+") || Long.parseLong(rawId) <= 0) {
            Ui.error("Vui lòng nhập ID hộ gia đình hoặc nhân khẩu hợp lệ (số nguyên dương)");
            return false;
        }
        LocalDate from = fromDate.getValue();
        LocalDate to = toDate.getValue();
        if (from != null && to != null && from.isAfter(to)) {
            Ui.error("Khoảng thời gian không hợp lệ: Từ ngày không được sau Đến ngày");
            return false;
        }
        return true;
    }

    private Map<String, Object> buildQuery(int page) {
        Map<String, Object> q = new LinkedHashMap<>();
        String rawId = targetId.getText().trim();
        Object scopeVal = scope.getValue() == null ? "HOUSEHOLD" : scope.getValue().value();
        if (!rawId.isEmpty() && rawId.matches("\\d+")) {
            if ("RESIDENT".equals(scopeVal)) {
                q.put("residentId", Long.parseLong(rawId));
            } else {
                q.put("householdId", Long.parseLong(rawId));
            }
        }
        if (fromDate.getValue() != null) q.put("fromDate", fromDate.getValue().toString());
        if (toDate.getValue() != null) q.put("toDate", toDate.getValue().toString());
        if (eventType.getValue() != null && eventType.getValue().value() != null) {
            q.put("eventType", eventType.getValue().value());
        }
        q.put("page", page);
        q.put("size", 20);
        q.put("sortBy", "occurredOn");
        q.put("sortDir", "DESC");
        return q;
    }

    private void showDetail(JsonNode n) {
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(8);
        g.setPadding(new Insets(14));

        String[][] rows = {
                {"ID bản ghi", n.path("id").asText("")},
                {"Ngày hiệu lực", Ui.dmy(n.path("occurredOn").asText(""))},
                {"Loại sự kiện", eventLabel(n.path("eventType").asText("")) + " (" + n.path("eventType").asText("") + ")"},
                {"Nhân khẩu", n.path("residentName").asText("") + " (ID: " + n.path("residentId").asText("") + ")"},
                {"Hộ gia đình", n.path("householdCode").asText("") + (n.path("householdId").isMissingNode() || n.path("householdId").isNull()
                        ? "" : " (ID: " + n.path("householdId").asText("") + ")")},
                {"Người ghi nhận", n.path("recordedBy").asText("")},
                {"Thời điểm tạo", formatTimestamp(n.path("createdAt").asText(""))}
        };
        int r = 0;
        for (String[] pair : rows) {
            Label k = new Label(pair[0] + ":");
            k.setStyle("-fx-font-weight: bold;");
            g.add(k, 0, r);
            g.add(new Label(pair[1]), 1, r++);
        }

        addTextAreaRow(g, r++, "Giá trị cũ:", n.path("oldValue").asText(""));
        addTextAreaRow(g, r, "Giá trị mới:", n.path("newValue").asText(""));

        Dialog<Void> d = new Dialog<>();
        d.setTitle("Chi tiết biến động nhân khẩu #" + n.path("id").asText(""));
        d.getDialogPane().setContent(g);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        d.showAndWait();
    }

    private static void addTextAreaRow(GridPane g, int row, String label, String value) {
        Label l = new Label(label);
        l.setStyle("-fx-font-weight: bold;");
        TextArea ta = new TextArea(value);
        ta.setEditable(false);
        ta.setWrapText(true);
        ta.setPrefRowCount(3);
        ta.setPrefColumnCount(42);
        g.add(l, 0, row);
        g.add(ta, 1, row);
    }

    private void exportMonthlyChanges(Session session) {
        LocalDate anchor = fromDate.getValue() != null
                ? fromDate.getValue()
                : (toDate.getValue() != null ? toDate.getValue() : LocalDate.now());
        YearMonth rawYm = YearMonth.from(anchor);
        YearMonth ym = rawYm.isAfter(YearMonth.now()) ? YearMonth.now() : rawYm;
        String period = ym.toString();
        String periodDisplay = String.format("%02d/%04d", ym.getMonthValue(), ym.getYear());

        FileChooser fc = new FileChooser();
        fc.setTitle("Xuất danh sách biến động nhân khẩu theo tháng (UC-HOM-008 LC2 / UC-REP-003)");
        fc.setInitialFileName("bien-dong-nhan-khau-" + period + ".xlsx");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Tệp Excel (*.xlsx)", "*.xlsx"));
        File target = fc.showSaveDialog(getScene().getWindow());
        if (target == null) return;

        Map<String, Object> q = Map.of(
                "period", period,
                "reportType", "CHANGES_ONLY",
                "template", "AUTHORITY",
                "format", "XLSX"
        );
        Ui.async(() -> session.api().download("/api/v1/rep/resident-reports/export", q), bytes -> {
            try {
                Files.write(target.toPath(), bytes);
                Ui.info("Đã xuất báo cáo biến động tháng " + periodDisplay
                        + " tới:\n" + target.getAbsolutePath());
            } catch (Exception ex) {
                Ui.error("Không ghi được tệp Excel: " + ex.getMessage());
            }
        });
    }

    private static String eventLabel(String code) {
        for (Option o : EVENT_TYPES) {
            if (Objects.equals(o.value(), code)) return o.label();
        }
        return code;
    }

    private static String formatTimestamp(String ts) {
        if (ts == null || ts.length() < 10) return ts == null ? "" : ts;
        String datePart = Ui.dmy(ts.substring(0, 10));
        return ts.length() > 10 ? datePart + ts.substring(10) : datePart;
    }
}
