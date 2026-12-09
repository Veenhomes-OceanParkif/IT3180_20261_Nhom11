package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.FormDialog.Option;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Màn hình Cảnh báo hết hạn tạm trú / tạm vắng – UC-HOM-009 (FR-HOM-013, BR-HOM-010, BR-HOM-011).
 * Chỉ hiển thị với vai trò RESIDENT_MANAGER. Hệ thống chỉ đánh dấu cảnh báo, không tự động đổi trạng thái cư trú.
 */
final class HomAlertsPane extends BorderPane {

    private static final List<Option> TYPE_OPTIONS = List.of(
            new Option(null, "Tất cả loại"),
            new Option("TEMPORARY_RESIDENCE", "Tạm trú"),
            new Option("TEMPORARY_ABSENCE", "Tạm vắng")
    );

    private static final List<Option> STATE_OPTIONS = List.of(
            new Option(null, "Mọi tình trạng"),
            new Option("EXPIRED", "Đã quá hạn"),
            new Option("UPCOMING", "Sắp hết hạn")
    );

    private final Session session;
    private final TextField daysAheadField = new TextField();
    private final ComboBox<Option> typeFilter = new ComboBox<>();
    private final ComboBox<Option> stateFilter = new ComboBox<>();
    private final TableView<JsonNode> table = new TableView<>();
    private final Label summaryLabel = new Label();
    private List<JsonNode> rawAlerts = List.of();

    HomAlertsPane(Session session) {
        this.session = session;

        daysAheadField.setPromptText("Mặc định (7)");
        daysAheadField.setPrefWidth(95);

        typeFilter.getItems().addAll(TYPE_OPTIONS);
        typeFilter.getSelectionModel().selectFirst();
        typeFilter.setOnAction(e -> applyLocalFilter());

        stateFilter.getItems().addAll(STATE_OPTIONS);
        stateFilter.getSelectionModel().selectFirst();
        stateFilter.setOnAction(e -> applyLocalFilter());

        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("Không có bản ghi tạm trú / tạm vắng nào sắp hết hạn hoặc quá hạn"));
        table.getColumns().addAll(List.of(
                Ui.col("Loại", 95, Ui.text("recordTypeLabel")),
                Ui.col("Nhân khẩu", 165, Ui.text("residentName")),
                Ui.col("Căn hộ", 85, Ui.text("unitCode")),
                Ui.col("Hộ gia đình", 100, Ui.text("householdCode")),
                Ui.col("Từ ngày", 100, Ui.date("startDate")),
                Ui.col("Ngày hết hạn", 105, Ui.date("expiryDate")),
                Ui.col("Số ngày còn lại", 110, n -> String.valueOf(n.path("daysRemaining").asLong())),
                Ui.col("Tình trạng", 150, HomAlertsPane::formatAlertStatus)
        ));

        Button loadBtn = new Button("Tải cảnh báo");
        loadBtn.setDefaultButton(true);
        loadBtn.setOnAction(e -> reload());

        Button saveConfigBtn = new Button("Lưu ngưỡng mặc định");
        saveConfigBtn.setOnAction(e -> updateDefaultThreshold());

        Button handleBtn = new Button("Gia hạn / Kết thúc (UC-HOM-006)");
        handleBtn.setOnAction(e -> {
            JsonNode sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) {
                Ui.info("Vui lòng chọn một dòng cảnh báo để gia hạn hoặc kết thúc");
                return;
            }
            HomDialogs.showTemporaryRecordsDialog(session, true, sel, this::reload);
        });

        summaryLabel.setWrapText(true);
        updateSummaryStyle(0);
        summaryLabel.setText("Đang tải danh sách cảnh báo hết hạn tạm trú / tạm vắng...");

        HBox bar = new HBox(8,
                new Label("Báo trước (ngày):"), daysAheadField,
                loadBtn, saveConfigBtn,
                new Separator(),
                typeFilter, stateFilter,
                new Separator(),
                handleBtn);
        bar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        VBox top = new VBox(8, bar, summaryLabel);
        BorderPane.setMargin(top, new Insets(0, 0, 8, 0));

        setTop(top);
        setCenter(table);
        setPadding(new Insets(12));

        reload();
    }

    void reload() {
        String rawDays = daysAheadField.getText().trim();
        Map<String, Object> query = null;
        if (!rawDays.isEmpty()) {
            Integer parsed = parsePositiveDays(rawDays);
            if (parsed == null) return;
            query = new LinkedHashMap<>();
            query.put("daysAhead", parsed);
        }
        final Map<String, Object> q = query;
        Ui.async(() -> session.api().get("/api/v1/hom/temporary-records/alerts", q), arr -> {
            rawAlerts = Ui.list(arr);
            applyLocalFilter();
        });
    }

    /** UC-HOM-009 LC1: Điều chỉnh tham số cấu hình số ngày báo trước trên hệ thống. */
    private void updateDefaultThreshold() {
        String rawDays = daysAheadField.getText().trim();
        if (rawDays.isEmpty()) {
            Ui.info("Nhập số ngày báo trước (số nguyên dương, ví dụ: 7 hoặc 14) vào ô 'Báo trước (ngày)' trước khi lưu.");
            return;
        }
        Integer days = parsePositiveDays(rawDays);
        if (days == null) return;
        if (!Ui.confirm("Xác nhận cập nhật ngưỡng cảnh báo mặc định thành " + days + " ngày trước khi hết hạn?")) {
            return;
        }
        Ui.async(() -> session.api().put("/api/v1/hom/temporary-records/alerts/config", Map.of("daysAhead", days)), r -> {
            int updated = r.path("daysAhead").asInt(days);
            daysAheadField.setText(String.valueOf(updated));
            Ui.info("Đã cập nhật ngưỡng cảnh báo mặc định: " + updated + " ngày");
            reload();
        });
    }

    private void applyLocalFilter() {
        Object typeVal = typeFilter.getValue() == null ? null : typeFilter.getValue().value();
        Object stateVal = stateFilter.getValue() == null ? null : stateFilter.getValue().value();

        List<JsonNode> filtered = new ArrayList<>();
        long overdueCount = 0;
        for (JsonNode n : rawAlerts) {
            boolean exp = n.path("expired").asBoolean(false);
            if (exp) overdueCount++;
            if (typeVal != null && !Objects.equals(typeVal, n.path("recordType").asText(""))) continue;
            if ("EXPIRED".equals(stateVal) && !exp) continue;
            if ("UPCOMING".equals(stateVal) && exp) continue;
            filtered.add(n);
        }
        table.getItems().setAll(filtered);

        long upcomingCount = rawAlerts.size() - overdueCount;
        updateSummaryStyle(overdueCount);
        summaryLabel.setText("Tổng cảnh báo: " + rawAlerts.size()
                + "  |  Đã quá hạn: " + overdueCount
                + "  |  Sắp hết hạn: " + upcomingCount
                + "  —  Hệ thống chỉ đánh dấu cảnh báo, không tự động đổi trạng thái cư trú (UC-HOM-009).");
    }

    private void updateSummaryStyle(long overdueCount) {
        if (overdueCount > 0) {
            summaryLabel.setStyle("-fx-background-color: #fff7ed; -fx-border-color: #fb923c; -fx-border-radius: 4;"
                    + " -fx-background-radius: 4; -fx-text-fill: #c2410c; -fx-padding: 6 10; -fx-font-weight: bold;");
        } else {
            summaryLabel.setStyle("-fx-background-color: #f8fafc; -fx-border-color: #cbd5e1; -fx-border-radius: 4;"
                    + " -fx-background-radius: 4; -fx-text-fill: #334155; -fx-padding: 6 10;");
        }
    }

    private static Integer parsePositiveDays(String raw) {
        if (!raw.matches("\\d+")) {
            Ui.error("Số ngày báo trước phải là số nguyên dương (>= 1)");
            return null;
        }
        try {
            int val = Integer.parseInt(raw);
            if (val <= 0) {
                Ui.error("Số ngày báo trước phải là số nguyên dương (>= 1)");
                return null;
            }
            return val;
        } catch (NumberFormatException e) {
            Ui.error("Số ngày báo trước không hợp lệ");
            return null;
        }
    }

    private static String formatAlertStatus(JsonNode n) {
        long rem = n.path("daysRemaining").asLong();
        boolean exp = n.path("expired").asBoolean(false);
        if (exp) return "⚠ Quá hạn " + Math.abs(rem) + " ngày";
        if (rem == 0) return "⚠ Hết hạn hôm nay";
        return "Còn " + rem + " ngày";
    }
}
