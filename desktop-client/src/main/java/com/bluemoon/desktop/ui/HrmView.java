package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.FormDialog.Field;
import com.bluemoon.desktop.ui.FormDialog.Option;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;

import java.util.*;

/** UC-HRM-001 / FR-HRM-004: hồ sơ nhân sự và danh mục bộ phận, chức danh. Chỉ ADMIN. */
public class HrmView extends BorderPane {

    private static final List<Option> STATUS = List.of(
            new Option("WORKING", "Đang làm việc"),
            new Option("ON_LEAVE", "Nghỉ phép"),
            new Option("RESIGNED", "Đã nghỉ việc"));

    private final Session session;
    private final PagedPane pane;
    private final TextField keyword = new TextField();
    private final TextField nationalId = new TextField();
    private final ComboBox<Option> statusFilter = new ComboBox<>();
    private List<Option> departments = List.of();
    private List<Option> positions = List.of();

    public HrmView(Session session) {
        this.session = session;
        setPadding(new Insets(12));

        pane = new PagedPane(List.of(
                Ui.col("Mã NV", 90, Ui.text("employeeCode")),
                Ui.col("Họ tên", 170, Ui.text("fullName")),
                Ui.col("Ngày sinh", 90, Ui.date("dateOfBirth")),
                Ui.col("CCCD", 100, Ui.text("nationalId")),
                Ui.col("SĐT", 110, n -> Ui.phone(n.path("phone").asText())),
                Ui.col("Bộ phận", 130, Ui.text("departmentName")),
                Ui.col("Chức danh", 150, Ui.text("jobPositionName")),
                Ui.col("Trạng thái", 110, n -> label(STATUS, n.path("status").asText()))),
                page -> () -> session.api().get("/api/v1/hrm/employees", queryMap(page)));

        keyword.setPromptText("Họ tên / mã nhân viên");
        nationalId.setPromptText("CCCD (9 hoặc 12 số)");
        statusFilter.getItems().add(new Option(null, "Tất cả trạng thái"));
        statusFilter.getItems().addAll(STATUS);
        statusFilter.getSelectionModel().selectFirst();

        Button search = new Button("Tìm");
        search.setDefaultButton(true);
        search.setOnAction(e -> {
            String nid = nationalId.getText().trim();
            if (!nid.isEmpty() && !nid.matches("\\d{9}|\\d{12}")) {
                Ui.error("CCCD/CMND phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)");
                return;
            }
            pane.search();
        });
        Button add = new Button("Thêm hồ sơ");
        add.setOnAction(e -> addEmployee());
        Button edit = new Button("Sửa / đổi trạng thái");
        edit.setOnAction(e -> editEmployee());
        Button del = new Button("Xóa (chuyển Đã nghỉ việc)");
        del.setOnAction(e -> deleteEmployee());
        Button catalog = new Button("Danh mục");
        catalog.setOnAction(e -> manageCatalog());

        HBox bar = new HBox(8, keyword, nationalId, statusFilter, search, new Separator(), add, edit, del, catalog);
        pane.setToolbar(bar);
        setCenter(pane);

        loadCatalogs(pane::search);
    }

    private Map<String, Object> queryMap(int page) {
        Map<String, Object> q = new LinkedHashMap<>();
        q.put("keyword", keyword.getText().trim());
        q.put("nationalId", nationalId.getText().trim());
        Option st = statusFilter.getValue();
        q.put("status", st == null ? null : st.value());
        q.put("page", page);
        q.put("size", 20);
        return q;
    }

    private static String label(List<Option> options, String value) {
        for (Option o : options) if (Objects.equals(o.value(), value)) return o.label();
        return value;
    }

    private void loadCatalogs(Runnable done) {
        Ui.async(() -> session.api().get("/api/v1/hrm/departments", null), d -> {
            departments = toOptions(d);
            Ui.async(() -> session.api().get("/api/v1/hrm/job-positions", null), p -> {
                positions = toOptions(p);
                done.run();
            });
        });
    }

    private static List<Option> toOptions(JsonNode arr) {
        List<Option> out = new ArrayList<>();
        for (JsonNode n : arr) {
            out.add(new Option(n.path("id").asLong(), n.path("code").asText() + " - " + n.path("name").asText()));
        }
        return out;
    }

    private void addEmployee() {
        if (departments.isEmpty() || positions.isEmpty()) {
            Ui.info("Cần tạo danh mục bộ phận và chức danh trước (nút \"Danh mục\")");
            return;
        }
        FormDialog.show("Thêm hồ sơ nhân sự", List.of(
                Field.text("employeeCode", "Mã nhân viên").required(),
                Field.text("fullName", "Họ tên").required(),
                Field.date("dateOfBirth", "Ngày sinh").required(),
                Field.text("nationalId", "CCCD/CMND").required()
                        .pattern("\\d{9}|\\d{12}", "phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)"),
                Field.text("phone", "Số điện thoại").required().pattern("\\d{10}", "phải đúng 10 chữ số"),
                Field.text("email", "Email").pattern("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", "không đúng định dạng"),
                Field.combo("departmentId", "Bộ phận", departments).required(),
                Field.combo("jobPositionId", "Chức danh", positions).required(),
                Field.combo("status", "Trạng thái", STATUS).value("WORKING"),
                Field.date("hiredOn", "Ngày vào làm")
        )).ifPresent(body -> {
            if (!Ui.confirm("Xác nhận lưu hồ sơ nhân sự mới?")) return;
            Ui.async(() -> session.api().post("/api/v1/hrm/employees", body), r -> {
                Ui.info("Tạo hồ sơ nhân sự thành công");
                pane.reload();
            });
        });
    }

    private void editEmployee() {
        JsonNode sel = pane.requireSelection();
        if (sel == null) return;
        FormDialog.show("Sửa hồ sơ " + sel.path("employeeCode").asText(), List.of(
                Field.text("fullName", "Họ tên").required().value(sel.path("fullName").asText()),
                Field.text("phone", "Số điện thoại").required().value(sel.path("phone").asText())
                        .pattern("\\d{10}", "phải đúng 10 chữ số"),
                Field.text("email", "Email").value(sel.path("email").asText(""))
                        .pattern("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", "không đúng định dạng"),
                Field.combo("departmentId", "Bộ phận", departments).value(sel.path("departmentId").asLong()),
                Field.combo("jobPositionId", "Chức danh", positions).value(sel.path("jobPositionId").asLong()),
                Field.combo("status", "Trạng thái", STATUS).value(sel.path("status").asText()),
                Field.date("hiredOn", "Ngày vào làm").value(sel.path("hiredOn").asText(""))
        )).ifPresent(body -> {
            if (!Ui.confirm("Xác nhận lưu thay đổi hồ sơ?")) return;
            Ui.async(() -> session.api().put("/api/v1/hrm/employees/" + sel.path("id").asLong(), body), r -> {
                Ui.info("Cập nhật hồ sơ nhân sự thành công");
                pane.reload();
            });
        });
    }

    private void deleteEmployee() {
        JsonNode sel = pane.requireSelection();
        if (sel == null) return;
        if (!Ui.confirm("Chuyển hồ sơ " + sel.path("employeeCode").asText() + " - " + sel.path("fullName").asText()
                + " sang trạng thái Đã nghỉ việc?\n(Hệ thống không xóa vật lý hồ sơ.)")) return;
        Ui.async(() -> session.api().delete("/api/v1/hrm/employees/" + sel.path("id").asLong()), r -> {
            Ui.info("Đã chuyển hồ sơ sang trạng thái Đã nghỉ việc");
            pane.reload();
        });
    }

    // ------------------------------------------------------------------ danh mục
    private void manageCatalog() {
        Dialog<Void> dlg = new Dialog<>();
        dlg.setTitle("Danh mục bộ phận và chức danh");
        dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        TabPane tabs = new TabPane(
                catalogTab("Bộ phận", "/api/v1/hrm/departments"),
                catalogTab("Chức danh", "/api/v1/hrm/job-positions"));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.setPrefSize(520, 380);
        dlg.getDialogPane().setContent(tabs);
        dlg.showAndWait();
        loadCatalogs(pane::reload);
    }

    private Tab catalogTab(String title, String path) {
        TableView<JsonNode> table = new TableView<>();
        table.getColumns().addAll(List.of(Ui.col("Mã", 120, Ui.text("code")), Ui.col("Tên", 300, Ui.text("name"))));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Runnable reload = () -> Ui.async(() -> session.api().get(path, null),
                d -> table.getItems().setAll(Ui.list(d)));
        Button add = new Button("Thêm");
        add.setOnAction(e -> FormDialog.show("Thêm " + title.toLowerCase(), List.of(
                Field.text("code", "Mã").required(), Field.text("name", "Tên").required()
        )).ifPresent(b -> Ui.async(() -> session.api().post(path, b), r -> reload.run())));
        Button edit = new Button("Sửa");
        edit.setOnAction(e -> {
            JsonNode sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) {
                Ui.info("Vui lòng chọn một dòng");
                return;
            }
            FormDialog.show("Sửa " + title.toLowerCase(), List.of(
                    Field.text("code", "Mã").required().value(sel.path("code").asText()),
                    Field.text("name", "Tên").required().value(sel.path("name").asText())
            )).ifPresent(b -> Ui.async(() -> session.api().put(path + "/" + sel.path("id").asLong(), b),
                    r -> reload.run()));
        });
        BorderPane bp = new BorderPane(table);
        bp.setTop(new HBox(8, add, edit));
        bp.setPadding(new Insets(8));
        reload.run();
        Tab t = new Tab(title, bp);
        return t;
    }
}
