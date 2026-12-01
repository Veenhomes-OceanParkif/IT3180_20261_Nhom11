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

/** AAS: quản lý tài khoản (chỉ ADMIN). Có thể liên kết tài khoản với hồ sơ nhân sự HRM (FR-HRM-003). */
public class AccountsView extends BorderPane {

    private static final List<Option> ROLES = List.of(
            new Option("ADMIN", "Quản trị viên"),
            new Option("ACCOUNTANT", "Kế toán"),
            new Option("RESIDENT_MANAGER", "Quản lý cư dân"));

    private final Session session;
    private final PagedPane pane;
    private final TextField keyword = new TextField();
    private final ComboBox<Option> roleFilter = new ComboBox<>();
    private final ComboBox<Option> statusFilter = new ComboBox<>();

    public AccountsView(Session session) {
        this.session = session;
        setPadding(new Insets(12));

        pane = new PagedPane(List.of(
                Ui.col("Tên đăng nhập", 120, Ui.text("username")),
                Ui.col("Họ tên", 170, Ui.text("fullName")),
                Ui.col("Vai trò", 120, n -> Ui.roleLabel(n.path("role").asText())),
                Ui.col("Trạng thái", 90, Ui.text("status")),
                Ui.col("SĐT", 100, n -> Ui.phone(n.path("phone").asText(""))),
                Ui.col("Email", 160, Ui.text("email")),
                Ui.col("Hồ sơ NV", 80, Ui.text("employeeId")),
                Ui.col("Đăng nhập cuối", 130, n -> n.path("lastLoginAt").asText("").replace('T', ' '))),
                page -> () -> {
                    Map<String, Object> q = new LinkedHashMap<>();
                    q.put("keyword", keyword.getText().trim());
                    q.put("role", roleFilter.getValue() == null ? null : roleFilter.getValue().value());
                    q.put("status", statusFilter.getValue() == null ? null : statusFilter.getValue().value());
                    q.put("page", page);
                    q.put("size", 20);
                    return session.api().get("/api/v1/admin/accounts", q);
                });

        keyword.setPromptText("Tên đăng nhập / họ tên");
        roleFilter.getItems().add(new Option(null, "Tất cả vai trò"));
        roleFilter.getItems().addAll(ROLES);
        roleFilter.getSelectionModel().selectFirst();
        statusFilter.getItems().addAll(new Option(null, "Tất cả trạng thái"),
                new Option("ACTIVE", "ACTIVE"), new Option("LOCKED", "LOCKED"), new Option("DISABLED", "DISABLED"));
        statusFilter.getSelectionModel().selectFirst();

        Button search = new Button("Tìm");
        search.setDefaultButton(true);
        search.setOnAction(e -> pane.search());
        Button add = new Button("Tạo tài khoản");
        add.setOnAction(e -> createAccount());
        Button edit = new Button("Sửa");
        edit.setOnAction(e -> editAccount());
        Button toggle = new Button("Khóa / Mở lại");
        toggle.setOnAction(e -> toggleStatus());
        Button unlock = new Button("Mở khóa 15p");
        unlock.setOnAction(e -> unlock());
        Button reset = new Button("Cấp lại mật khẩu");
        reset.setOnAction(e -> resetPassword());

        pane.setToolbar(new HBox(8, keyword, roleFilter, statusFilter, search, new Separator(),
                add, edit, toggle, unlock, reset));
        setCenter(pane);
        pane.search();
    }

    /** Danh sách hồ sơ nhân sự để liên kết; lỗi thì chỉ bỏ tùy chọn liên kết. */
    private List<Option> employeeOptions() {
        List<Option> out = new ArrayList<>();
        out.add(new Option(null, "(Không liên kết)"));
        try {
            JsonNode page = session.api().get("/api/v1/hrm/employees", Map.of("size", 100));
            for (JsonNode e : page.path("content")) {
                out.add(new Option(e.path("id").asLong(),
                        e.path("employeeCode").asText() + " - " + e.path("fullName").asText()));
            }
        } catch (Exception ignored) {
            // HRM chưa có dữ liệu hoặc lỗi: vẫn cho tạo tài khoản không liên kết
        }
        return out;
    }

    private void createAccount() {
        FormDialog.show("Tạo tài khoản", List.of(
                Field.text("username", "Tên đăng nhập (3-50 ký tự)").required().pattern("\\S{3,50}", "3-50 ký tự, không có dấu cách"),
                Field.text("fullName", "Họ tên").required(),
                Field.combo("role", "Vai trò", ROLES).required(),
                Field.password("temporaryPassword", "Mật khẩu tạm thời (≥ 8 ký tự)").required().pattern(".{8,}", "phải có ít nhất 8 ký tự"),
                Field.text("phone", "Số điện thoại").pattern("\\d{10}", "phải đúng 10 chữ số"),
                Field.text("email", "Email").pattern("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", "không đúng định dạng"),
                Field.combo("employeeId", "Liên kết hồ sơ nhân sự", employeeOptions())
        )).ifPresent(body -> {
            if (!Ui.confirm("Xác nhận tạo tài khoản mới? Người dùng phải đổi mật khẩu ở lần đăng nhập đầu.")) return;
            Ui.async(() -> session.api().post("/api/v1/admin/accounts", body), r -> {
                Ui.info("Tạo tài khoản thành công");
                pane.reload();
            });
        });
    }

    private void editAccount() {
        JsonNode sel = pane.requireSelection();
        if (sel == null) return;
        FormDialog.show("Sửa tài khoản " + sel.path("username").asText(), List.of(
                Field.text("fullName", "Họ tên").required().value(sel.path("fullName").asText()),
                Field.combo("role", "Vai trò", ROLES).value(sel.path("role").asText()),
                Field.text("phone", "Số điện thoại").value(sel.path("phone").asText(""))
                        .pattern("\\d{10}", "phải đúng 10 chữ số"),
                Field.text("email", "Email").value(sel.path("email").asText(""))
                        .pattern("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", "không đúng định dạng"),
                Field.combo("employeeId", "Liên kết hồ sơ nhân sự", employeeOptions())
                        .value(sel.path("employeeId").isMissingNode() ? null : sel.path("employeeId").asLong())
        )).ifPresent(body -> {
            if (!Ui.confirm("Xác nhận lưu thay đổi tài khoản?")) return;
            Ui.async(() -> session.api().put("/api/v1/admin/accounts/" + sel.path("id").asLong(), body), r -> {
                Ui.info("Cập nhật tài khoản thành công");
                pane.reload();
            });
        });
    }

    private void toggleStatus() {
        JsonNode sel = pane.requireSelection();
        if (sel == null) return;
        boolean disabled = "DISABLED".equals(sel.path("status").asText());
        String target = disabled ? "ACTIVE" : "DISABLED";
        if (!Ui.confirm((disabled ? "Mở lại" : "Vô hiệu hóa") + " tài khoản " + sel.path("username").asText() + "?")) return;
        Map<String, Object> body = Map.of("status", target);
        Ui.async(() -> session.api().patch("/api/v1/admin/accounts/" + sel.path("id").asLong() + "/status", body), r -> {
            Ui.info("Đã cập nhật trạng thái tài khoản");
            pane.reload();
        });
    }

    private void unlock() {
        JsonNode sel = pane.requireSelection();
        if (sel == null) return;
        Ui.async(() -> session.api().post("/api/v1/admin/accounts/" + sel.path("id").asLong() + "/unlock", null), r -> {
            Ui.info("Đã mở khóa tài khoản");
            pane.reload();
        });
    }

    private void resetPassword() {
        JsonNode sel = pane.requireSelection();
        if (sel == null) return;
        FormDialog.show("Cấp lại mật khẩu cho " + sel.path("username").asText(), List.of(
                Field.password("temporaryPassword", "Mật khẩu tạm thời (≥ 8 ký tự)").required()
                        .pattern(".{8,}", "phải có ít nhất 8 ký tự")
        )).ifPresent(body -> Ui.async(
                () -> session.api().post("/api/v1/admin/accounts/" + sel.path("id").asLong() + "/reset-password", body),
                r -> Ui.info("Đã cấp lại mật khẩu. Người dùng phải đổi mật khẩu khi đăng nhập.")));
    }
}
