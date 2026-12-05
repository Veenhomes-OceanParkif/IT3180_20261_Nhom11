package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.FormDialog.Option;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Màn hình Tra cứu và xuất Excel Nhật ký thao tác – UC-AAS-004 (WBS 3.1.1).
 * Chỉ hiển thị với vai trò ADMIN; dữ liệu chỉ xem, không sửa hoặc xóa.
 */
public class AuditLogsView extends BorderPane {

    private static final List<Option> TARGET_OPTIONS = List.of(
            new Option(null, "Mọi đối tượng"),
            new Option("SYSTEM", "Hệ thống (SYSTEM)"),
            new Option("USER_ACCOUNT", "Tài khoản (USER_ACCOUNT)"),
            new Option("UNIT", "Căn hộ (UNIT)"),
            new Option("UNIT_PARTY", "Chủ sở hữu/Thuê (UNIT_PARTY)"),
            new Option("HOUSEHOLD", "Hộ gia đình (HOUSEHOLD)"),
            new Option("RESIDENT", "Nhân khẩu (RESIDENT)"),
            new Option("EMPLOYEE", "Nhân sự (EMPLOYEE)"),
            new Option("FEE_TYPE", "Loại khoản thu (FEE_TYPE)"),
            new Option("FEE_POLICY", "Chính sách phí (FEE_POLICY)"),
            new Option("AUDIT_LOG", "Nhật ký (AUDIT_LOG)")
    );

    private final Session session;

    public AuditLogsView(Session session) {
        this.session = session;

        DatePicker fromDate = new DatePicker();
        fromDate.setPromptText("Từ ngày");
        fromDate.setPrefWidth(125);

        DatePicker toDate = new DatePicker();
        toDate.setPromptText("Đến ngày");
        toDate.setPrefWidth(125);

        TextField actor = new TextField();
        actor.setPromptText("Tài khoản");
        actor.setPrefWidth(120);

        TextField action = new TextField();
        action.setPromptText("Loại thao tác (vd: LOGIN)");
        action.setPrefWidth(155);

        ComboBox<Option> target = new ComboBox<>();
        target.getItems().addAll(TARGET_OPTIONS);
        target.getSelectionModel().selectFirst();

        TextField keyword = new TextField();
        keyword.setPromptText("Từ khóa chi tiết");
        keyword.setPrefWidth(150);

        PagedPane pane = new PagedPane(List.of(
                Ui.col("Thời điểm", 145, n -> formatTimestamp(n.path("createdAt").asText(""))),
                Ui.col("Tài khoản", 110, Ui.text("actorUsername")),
                Ui.col("Vai trò", 120, n -> Ui.roleLabel(n.path("actorRole").asText(""))),
                Ui.col("Thao tác", 170, Ui.text("actionType")),
                Ui.col("Đối tượng", 115, Ui.text("targetType")),
                Ui.col("Mã ĐT", 75, Ui.text("targetId")),
                Ui.col("Chi tiết", 280, Ui.text("details")),
                Ui.col("IP", 105, Ui.text("clientIp"))),
                page -> () -> session.api().get("/api/v1/admin/audit-logs",
                        buildQuery(fromDate.getValue(), toDate.getValue(), actor, action, target, keyword, page)));

        Button search = new Button("Tìm");
        search.setDefaultButton(true);
        search.setOnAction(e -> {
            if (!validateDates(fromDate.getValue(), toDate.getValue())) return;
            pane.search();
        });

        Button detail = new Button("Chi tiết");
        detail.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel != null) showDetail(sel.path("id").asLong());
        });

        Button export = new Button("Xuất Excel");
        export.setOnAction(e -> {
            if (!validateDates(fromDate.getValue(), toDate.getValue())) return;
            exportExcel(fromDate.getValue(), toDate.getValue(), actor, action, target, keyword);
        });

        pane.setToolbar(new HBox(8, fromDate, toDate, actor, action, target, keyword, search,
                new Separator(), detail, export));
        pane.setPadding(new Insets(12));
        setCenter(pane);
        pane.search();
    }

    private boolean validateDates(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            Ui.error("Khoảng thời gian không hợp lệ: Từ ngày không được sau Đến ngày");
            return false;
        }
        return true;
    }

    private Map<String, Object> buildQuery(LocalDate from, LocalDate to,
                                           TextField actor, TextField action,
                                           ComboBox<Option> target, TextField keyword,
                                           Integer page) {
        Map<String, Object> q = new LinkedHashMap<>();
        if (from != null) q.put("fromDate", from.toString());
        if (to != null) q.put("toDate", to.toString());
        q.put("actorUsername", actor.getText().trim());
        q.put("actionType", action.getText().trim());
        q.put("targetType", target.getValue() == null ? null : target.getValue().value());
        q.put("keyword", keyword.getText().trim());
        if (page != null) {
            q.put("page", page);
            q.put("size", 20);
        }
        return q;
    }

    private void showDetail(long id) {
        Ui.async(() -> session.api().get("/api/v1/admin/audit-logs/" + id, null), n -> {
            GridPane g = new GridPane();
            g.setHgap(12);
            g.setVgap(8);
            g.setPadding(new Insets(14));
            String[][] rows = {
                    {"ID bản ghi", n.path("id").asText()},
                    {"Thời điểm", formatTimestamp(n.path("createdAt").asText(""))},
                    {"Tài khoản thực hiện", n.path("actorUsername").asText()},
                    {"Vai trò", Ui.roleLabel(n.path("actorRole").asText(""))},
                    {"Loại thao tác", n.path("actionType").asText()},
                    {"Loại đối tượng", n.path("targetType").asText("")},
                    {"Mã đối tượng", n.path("targetId").asText("")},
                    {"Địa chỉ IP", n.path("clientIp").asText("")}
            };
            int r = 0;
            for (String[] pair : rows) {
                Label k = new Label(pair[0] + ":");
                k.setStyle("-fx-font-weight: bold;");
                g.add(k, 0, r);
                g.add(new Label(pair[1]), 1, r++);
            }
            TextArea details = new TextArea(n.path("details").asText(""));
            details.setEditable(false);
            details.setWrapText(true);
            details.setPrefRowCount(4);
            Label dl = new Label("Chi tiết:");
            dl.setStyle("-fx-font-weight: bold;");
            g.add(dl, 0, r);
            g.add(details, 1, r);

            Dialog<Void> d = new Dialog<>();
            d.setTitle("Chi tiết nhật ký thao tác #" + id);
            d.getDialogPane().setContent(g);
            d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            d.showAndWait();
        });
    }

    private void exportExcel(LocalDate from, LocalDate to,
                             TextField actor, TextField action,
                             ComboBox<Option> target, TextField keyword) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Lưu tệp Nhật ký thao tác");
        fc.setInitialFileName("audit-logs.xlsx");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel (*.xlsx)", "*.xlsx"));
        File file = fc.showSaveDialog(getScene().getWindow());
        if (file == null) return;

        Map<String, Object> q = buildQuery(from, to, actor, action, target, keyword, null);
        Ui.async(() -> session.api().download("/api/v1/admin/audit-logs/export", q), bytes -> {
            try {
                Files.write(file.toPath(), bytes);
                Ui.info("Đã xuất tệp Nhật ký thao tác: " + file.getAbsolutePath());
            } catch (Exception ex) {
                Ui.error("Không ghi được tệp: " + ex.getMessage());
            }
        });
    }

    private static String formatTimestamp(String ts) {
        if (ts == null || ts.length() < 10) return ts == null ? "" : ts;
        String datePart = Ui.dmy(ts.substring(0, 10));
        return ts.length() > 10 ? datePart + ts.substring(10) : datePart;
    }
}
