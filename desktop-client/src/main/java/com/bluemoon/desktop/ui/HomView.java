package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.FormDialog.Field;
import com.bluemoon.desktop.ui.FormDialog.Option;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.stage.FileChooser;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;

import java.io.File;
import java.nio.file.Files;
import java.util.*;

/**
 * HOM: Căn hộ, Hộ gia đình, Nhân khẩu (UC-HOM-001..007).
 * Chỉ RESIDENT_MANAGER được thêm/sửa/ngừng sử dụng; ADMIN và ACCOUNTANT chỉ xem/xuất.
 */
public class HomView extends TabPane {

    private static final List<Option> UNIT_TYPES = List.of(
            new Option("APARTMENT", "Căn hộ"), new Option("PENTHOUSE", "Penthouse"), new Option("KIOSK", "Kiosk"));
    private static final List<Option> GENDERS = List.of(
            new Option("MALE", "Nam"), new Option("FEMALE", "Nữ"), new Option("OTHER", "Khác"));
    private static final List<Option> RESIDENCE = List.of(
            new Option("PERMANENT_RESIDENCE", "Thường trú"), new Option("TEMPORARY_RESIDENCE", "Tạm trú"),
            new Option("TEMPORARY_ABSENCE", "Tạm vắng"));
    private static final String PHONE_RE = "\\d{10}";

    private final Session session;
    private final boolean canWrite;

    public HomView(Session session) {
        this.session = session;
        this.canWrite = session.canWriteHom();
        setTabClosingPolicy(TabClosingPolicy.UNAVAILABLE);
        getTabs().addAll(new Tab("Căn hộ", unitsPane()), new Tab("Hộ gia đình", householdsPane()),
                new Tab("Nhân khẩu", residentsPane()));
        if (canWrite) {
            getTabs().add(new Tab("Cảnh báo tạm trú/vắng", new HomAlertsPane(session)));
        }
    }

    private static String enumLabel(List<Option> options, String value) {
        for (Option o : options) if (Objects.equals(o.value(), value)) return o.label();
        return value;
    }

    private Button action(String text, Runnable r) {
        Button b = new Button(text);
        b.setOnAction(e -> r.run());
        b.setVisible(canWrite);
        b.setManaged(canWrite);
        return b;
    }

    // ================================================================== Căn hộ
    private Node unitsPane() {
        TextField keyword = new TextField();
        keyword.setPromptText("Mã căn hộ");
        TextField floor = new TextField();
        floor.setPromptText("Tầng");
        floor.setPrefWidth(60);
        ComboBox<Option> type = new ComboBox<>();
        type.getItems().add(new Option(null, "Tất cả loại"));
        type.getItems().addAll(UNIT_TYPES);
        type.getSelectionModel().selectFirst();
        ComboBox<Option> occ = new ComboBox<>();
        occ.getItems().addAll(new Option(null, "Tất cả"), new Option(true, "Đang có người ở"), new Option(false, "Trống"));
        occ.getSelectionModel().selectFirst();
        CheckBox inactive = new CheckBox("Gồm căn đã ngừng");

        PagedPane pane = new PagedPane(List.of(
                Ui.col("Mã căn hộ", 100, Ui.text("unitCode")),
                Ui.col("Loại", 90, n -> enumLabel(UNIT_TYPES, n.path("unitType").asText())),
                Ui.col("Tầng", 60, Ui.text("floorNumber")),
                Ui.col("Diện tích (m²)", 100, Ui.text("areaM2")),
                Ui.col("Cư trú", 120, Ui.text("occupancyStatus")),
                Ui.col("Hộ hiện tại", 110, Ui.text("currentHouseholdCode")),
                Ui.col("Chủ hộ", 150, Ui.text("currentHeadName")),
                Ui.col("Sử dụng", 80, n -> n.path("active").asBoolean() ? "Đang dùng" : "Ngừng")),
                page -> () -> session.api().get("/api/v1/hom/units", unitQuery(keyword, floor, type, occ, inactive, page)));

        Button search = new Button("Tìm");
        search.setDefaultButton(true);
        search.setOnAction(e -> {
            if (!floor.getText().isBlank() && !floor.getText().trim().matches("\\d+")) {
                Ui.error("Tầng phải là số nguyên dương");
                return;
            }
            pane.search();
        });
        Button export = new Button("Xuất Excel");
        export.setOnAction(e -> exportUnits(keyword, floor, type, occ, inactive));
        Button detail = new Button("Chi tiết");
        detail.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel != null) showUnitDetail(sel.path("id").asLong());
        });

        Button add = action("Thêm căn hộ", () -> FormDialog.show("Thêm căn hộ", List.of(
                Field.text("unitCode", "Mã căn hộ").required(),
                Field.combo("unitType", "Loại", UNIT_TYPES).required(),
                Field.integer("floorNumber", "Tầng").required(),
                Field.decimal("areaM2", "Diện tích (m²)").required()
        )).ifPresent(b -> Ui.async(() -> session.api().post("/api/v1/hom/units", b), r -> {
            Ui.info("Tạo căn hộ thành công");
            pane.reload();
        })));
        Button edit = action("Sửa", () -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            FormDialog.show("Sửa căn hộ " + sel.path("unitCode").asText(), List.of(
                    Field.combo("unitType", "Loại", UNIT_TYPES).required().value(sel.path("unitType").asText()),
                    Field.integer("floorNumber", "Tầng").required().value(sel.path("floorNumber").asText()),
                    Field.decimal("areaM2", "Diện tích (m²)").required().value(sel.path("areaM2").asText())
            )).ifPresent(b -> Ui.async(() -> session.api().put("/api/v1/hom/units/" + sel.path("id").asLong(), b), r -> {
                Ui.info("Cập nhật căn hộ thành công");
                pane.reload();
            }));
        });
        Button off = action("Ngừng sử dụng", () -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            if (!Ui.confirm("Ngừng sử dụng căn hộ " + sel.path("unitCode").asText() + "?")) return;
            Ui.async(() -> session.api().patch("/api/v1/hom/units/" + sel.path("id").asLong() + "/deactivate", null), r -> {
                Ui.info("Đã ngừng sử dụng căn hộ");
                pane.reload();
            });
        });

        pane.setToolbar(new HBox(8, keyword, floor, type, occ, inactive, search, new Separator(),
                detail, add, edit, off, export));
        pane.setPadding(new Insets(12));
        pane.search();
        return pane;
    }

    private static Map<String, Object> unitQuery(TextField keyword, TextField floor, ComboBox<Option> type,
                                                 ComboBox<Option> occ, CheckBox inactive, int page) {
        Map<String, Object> q = new LinkedHashMap<>();
        q.put("keyword", keyword.getText().trim());
        q.put("floorNumber", floor.getText().trim());
        q.put("unitType", type.getValue() == null ? null : type.getValue().value());
        q.put("occupied", occ.getValue() == null ? null : occ.getValue().value());
        q.put("includeInactive", inactive.isSelected());
        q.put("page", page);
        q.put("size", 20);
        return q;
    }

    private void exportUnits(TextField keyword, TextField floor, ComboBox<Option> type, ComboBox<Option> occ,
                             CheckBox inactive) {
        Map<String, Object> q = unitQuery(keyword, floor, type, occ, inactive, 0);
        q.remove("page");
        q.remove("size");
        downloadXlsx("Lưu danh sách căn hộ", "danh-sach-can-ho.xlsx", "/api/v1/hom/units/export", q);
    }

    private void downloadXlsx(String title, String defaultFileName, String path, Map<String, Object> query) {
        FileChooser fc = new FileChooser();
        fc.setTitle(title);
        fc.setInitialFileName(defaultFileName);
        File file = fc.showSaveDialog(getScene().getWindow());
        if (file == null) return;
        Ui.async(() -> session.api().download(path, query), bytes -> {
            try {
                Files.write(file.toPath(), bytes);
                Ui.info("Đã lưu file: " + file.getAbsolutePath());
            } catch (java.io.IOException ex) {
                Ui.error("Không ghi được file: " + ex.getMessage());
            }
        });
    }

    private void showUnitDetail(long id) {
        Ui.async(() -> session.api().get("/api/v1/hom/units/" + id, null), u -> {
            StringBuilder sb = new StringBuilder();
            sb.append("Căn hộ ").append(u.path("unitCode").asText())
              .append(" - tầng ").append(u.path("floorNumber").asText())
              .append(", ").append(u.path("areaM2").asText()).append(" m²\n")
              .append("Cư trú: ").append(u.path("occupancyStatus").asText("")).append('\n');
            if (u.has("currentHousehold")) {
                sb.append("Hộ hiện tại: ").append(u.path("currentHousehold").path("householdCode").asText())
                  .append(" - chủ hộ ").append(u.path("currentHousehold").path("currentHeadName").asText("")).append('\n');
            }
            sb.append("\nChủ sở hữu / đại diện thuê đang hiệu lực:\n");
            if (u.path("activeParties").isEmpty()) sb.append("  (chưa có)\n");
            for (JsonNode p : u.path("activeParties")) {
                sb.append("  - ").append(p.path("partyRole").asText().equals("OWNER") ? "Chủ sở hữu" : "Đại diện thuê")
                  .append(": ").append(p.path("fullName").asText())
                  .append(" (từ ").append(Ui.dmy(p.path("validFrom").asText())).append(")\n");
            }
            if (u.has("warning")) sb.append("\n").append(u.path("warning").asText());
            TextArea ta = new TextArea(sb.toString());
            ta.setEditable(false);
            ta.setPrefSize(480, 300);
            Dialog<Void> d = new Dialog<>();
            d.setTitle("Chi tiết căn hộ");
            d.getDialogPane().setContent(ta);
            d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            d.showAndWait();
        });
    }

    // ================================================================== Hộ gia đình
    private Node householdsPane() {
        TextField keyword = new TextField();
        keyword.setPromptText("Mã hộ / tên chủ hộ");
        TextField unitCode = new TextField();
        unitCode.setPromptText("Mã căn hộ");
        ComboBox<Option> status = new ComboBox<>();
        status.getItems().addAll(new Option(null, "Tất cả"), new Option("ACTIVE", "Đang cư trú"),
                new Option("ENDED", "Đã kết thúc"));
        status.getSelectionModel().selectFirst();

        PagedPane pane = new PagedPane(List.of(
                Ui.col("Mã hộ", 100, Ui.text("householdCode")),
                Ui.col("Căn hộ", 90, Ui.text("unitCode")),
                Ui.col("Tầng", 60, Ui.text("floorNumber")),
                Ui.col("Chủ hộ", 170, Ui.text("currentHeadName")),
                Ui.col("Số thành viên", 90, Ui.text("activeMemberCount")),
                Ui.col("Bắt đầu", 90, Ui.date("startedOn")),
                Ui.col("Kết thúc", 90, Ui.date("endedOn")),
                Ui.col("Trạng thái", 90, n -> "ACTIVE".equals(n.path("status").asText()) ? "Đang cư trú" : "Đã kết thúc")),
                page -> () -> {
                    Map<String, Object> q = new LinkedHashMap<>();
                    q.put("keyword", keyword.getText().trim());
                    q.put("unitCode", unitCode.getText().trim());
                    q.put("status", status.getValue() == null ? null : status.getValue().value());
                    q.put("page", page);
                    q.put("size", 20);
                    return session.api().get("/api/v1/hom/households", q);
                });

        Button search = new Button("Tìm");
        search.setDefaultButton(true);
        search.setOnAction(e -> pane.search());
        Button detail = new Button("Chi tiết / thành viên");
        detail.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel != null) showHouseholdDetail(sel.path("id").asLong(), pane);
        });
        Button add = action("Tạo hộ", () -> createHousehold(pane));
        Button edit = action("Sửa mã / ngày bắt đầu", () -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            FormDialog.show("Sửa hộ " + sel.path("householdCode").asText(), List.of(
                    Field.text("householdCode", "Mã hộ").required().value(sel.path("householdCode").asText()),
                    Field.date("startedOn", "Ngày bắt đầu cư trú").required().value(sel.path("startedOn").asText())
            )).ifPresent(b -> Ui.async(() -> session.api().put("/api/v1/hom/households/" + sel.path("id").asLong(), b), r -> {
                Ui.info("Cập nhật hộ gia đình thành công");
                pane.reload();
            }));
        });
        Button end = action("Kết thúc cư trú", () -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            FormDialog.show("Kết thúc cư trú hộ " + sel.path("householdCode").asText(), List.of(
                    Field.date("endedOn", "Ngày kết thúc").required(),
                    Field.text("reason", "Lý do")
            )).ifPresent(b -> {
                if (!Ui.confirm("Xác nhận kết thúc cư trú của hộ?")) return;
                Ui.async(() -> session.api().post("/api/v1/hom/households/" + sel.path("id").asLong() + "/end", b), r -> {
                    String w = r.path("warning").asText("");
                    Ui.info("Đã kết thúc cư trú" + (w.isBlank() ? "" : "\n" + w));
                    pane.reload();
                });
            });
        });

        pane.setToolbar(new HBox(8, keyword, unitCode, status, search, new Separator(), detail, add, edit, end));
        pane.setPadding(new Insets(12));
        pane.search();
        return pane;
    }

    private void createHousehold(PagedPane pane) {
        FormDialog.show("Tạo hộ gia đình (kèm thông tin chủ hộ)", List.of(
                Field.integer("unitId", "ID căn hộ (xem tab Căn hộ)").required(),
                Field.text("householdCode", "Mã hộ gia đình").required(),
                Field.date("startedOn", "Ngày bắt đầu cư trú").required(),
                Field.text("headFullName", "Họ tên chủ hộ").required(),
                Field.date("headDateOfBirth", "Ngày sinh chủ hộ").required(),
                Field.combo("headGender", "Giới tính chủ hộ", GENDERS).required(),
                Field.text("headNationalId", "CCCD/CMND chủ hộ").required()
                        .pattern("\\d{9}|\\d{12}", "phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)"),
                Field.text("headPhone", "SĐT chủ hộ").required().pattern(PHONE_RE, "phải đúng 10 chữ số"),
                Field.text("headEmail", "Email chủ hộ"),
                Field.text("headHometown", "Quê quán"),
                Field.text("headOccupation", "Nghề nghiệp")
        )).ifPresent(f -> {
            Map<String, Object> head = new LinkedHashMap<>();
            head.put("fullName", f.get("headFullName"));
            head.put("dateOfBirth", f.get("headDateOfBirth"));
            head.put("gender", f.get("headGender"));
            head.put("nationalId", f.get("headNationalId"));
            for (String k : new String[]{"Phone:phone", "Email:email", "Hometown:hometown", "Occupation:occupation"}) {
                String[] p = k.split(":");
                if (f.get("head" + p[0]) != null) head.put(p[1], f.get("head" + p[0]));
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("unitId", f.get("unitId"));
            body.put("householdCode", f.get("householdCode"));
            body.put("startedOn", f.get("startedOn"));
            body.put("head", head);
            if (!Ui.confirm("Xác nhận tạo hộ gia đình mới?")) return;
            Ui.async(() -> session.api().post("/api/v1/hom/households", body), r -> {
                Ui.info("Tạo hộ gia đình thành công");
                pane.reload();
            });
        });
    }

    private void showHouseholdDetail(long id, PagedPane parent) {
        Ui.async(() -> session.api().get("/api/v1/hom/households/" + id, null), h -> {
            TableView<JsonNode> members = new TableView<>();
            members.getColumns().addAll(List.of(
                    Ui.col("Họ tên", 160, Ui.text("fullName")),
                    Ui.col("Quan hệ", 90, Ui.text("relationshipToHead")),
                    Ui.col("Ngày sinh", 90, Ui.date("dateOfBirth")),
                    Ui.col("CCCD", 110, Ui.text("nationalId")),
                    Ui.col("Loại cư trú", 90, n -> enumLabel(RESIDENCE, n.path("residenceType").asText())),
                    Ui.col("Trạng thái", 90, Ui.text("lifecycleStatus")),
                    Ui.col("Chủ hộ", 60, n -> n.path("head").asBoolean() ? "✔" : "")));
            members.getItems().setAll(Ui.list(h.path("members")));
            members.setPrefSize(720, 280);

            Label title = new Label("Hộ " + h.path("householdCode").asText() + " - căn " + h.path("unitCode").asText()
                    + " - chủ hộ: " + h.path("currentHeadName").asText("(chưa có)"));
            Button addRes = action("Thêm nhân khẩu", () -> addResident(h.path("id").asLong(), () -> { }));
            Button changeHead = action("Đổi chủ hộ", () -> changeHead(h, members.getSelectionModel().getSelectedItem()));
            Button lifecycle = action("Chuyển đi / qua đời", () -> lifecycle(members.getSelectionModel().getSelectedItem()));
            BorderPane bp = new BorderPane(members);
            bp.setTop(new javafx.scene.layout.VBox(8, title, new HBox(8, addRes, changeHead, lifecycle)));
            bp.setPadding(new Insets(8));
            Dialog<Void> d = new Dialog<>();
            d.setTitle("Chi tiết hộ gia đình");
            d.getDialogPane().setContent(bp);
            d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            d.showAndWait();
            parent.reload();
        });
    }

    private void addResident(long householdId, Runnable done) {
        FormDialog.show("Thêm nhân khẩu vào hộ", List.of(
                Field.text("fullName", "Họ tên").required(),
                Field.date("dateOfBirth", "Ngày sinh").required(),
                Field.combo("gender", "Giới tính", GENDERS).required(),
                Field.text("nationalId", "CCCD/CMND (có thể để trống với trẻ nhỏ)")
                        .pattern("\\d{9}|\\d{12}", "phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)"),
                Field.text("relationshipToHead", "Quan hệ với chủ hộ").required(),
                Field.combo("residenceType", "Loại cư trú", RESIDENCE).required().value("PERMANENT_RESIDENCE"),
                Field.text("phone", "Số điện thoại").pattern(PHONE_RE, "phải đúng 10 chữ số"),
                Field.text("hometown", "Quê quán"),
                Field.text("occupation", "Nghề nghiệp"),
                Field.date("joinedOn", "Ngày vào hộ")
        )).ifPresent(b -> Ui.async(() -> session.api().post("/api/v1/hom/households/" + householdId + "/residents", b), r -> {
            Ui.info("Thêm nhân khẩu thành công (đóng hộp thoại chi tiết rồi mở lại để xem danh sách mới)");
            done.run();
        }));
    }

    private void changeHead(JsonNode household, JsonNode member) {
        if (member == null) {
            Ui.info("Chọn thành viên sẽ làm chủ hộ mới trong danh sách");
            return;
        }
        FormDialog.show("Đổi chủ hộ sang " + member.path("fullName").asText(), List.of(
                Field.date("effectiveDate", "Ngày hiệu lực").required(),
                Field.text("reason", "Lý do")
        )).ifPresent(f -> {
            Map<String, Object> body = new LinkedHashMap<>(f);
            body.put("newHeadResidentId", member.path("id").asLong());
            Ui.async(() -> session.api().post("/api/v1/hom/households/" + household.path("id").asLong() + "/change-head", body),
                    r -> Ui.info("Đã đổi chủ hộ"));
        });
    }

    private void lifecycle(JsonNode member) {
        if (member == null) {
            Ui.info("Chọn một nhân khẩu trong danh sách");
            return;
        }
        FormDialog.show("Cập nhật trạng thái " + member.path("fullName").asText(), List.of(
                Field.combo("targetStatus", "Trạng thái mới", List.of(
                        new Option("MOVED_OUT", "Đã chuyển đi"), new Option("DECEASED", "Đã qua đời"))).required(),
                Field.date("effectiveDate", "Ngày hiệu lực").required(),
                Field.text("reason", "Lý do"),
                Field.integer("newHeadResidentId", "ID chủ hộ mới (nếu người này là chủ hộ)")
        )).ifPresent(b -> {
            if (!Ui.confirm("Xác nhận cập nhật trạng thái nhân khẩu?")) return;
            Ui.async(() -> session.api().post("/api/v1/hom/residents/" + member.path("id").asLong() + "/lifecycle", b),
                    r -> Ui.info("Đã cập nhật trạng thái nhân khẩu"));
        });
    }

    // ================================================================== Nhân khẩu
    private Node residentsPane() {
        TextField name = new TextField();
        name.setPromptText("Họ tên");
        TextField nid = new TextField();
        nid.setPromptText("CCCD (9 hoặc 12 số)");
        TextField unit = new TextField();
        unit.setPromptText("Mã căn hộ");
        ComboBox<Option> life = new ComboBox<>();
        life.getItems().addAll(new Option(null, "Tất cả trạng thái"), new Option("ACTIVE", "Đang cư trú"),
                new Option("MOVED_OUT", "Đã chuyển đi"), new Option("DECEASED", "Đã qua đời"));
        life.getSelectionModel().selectFirst();

        PagedPane pane = new PagedPane(List.of(
                Ui.col("Họ tên", 160, Ui.text("fullName")),
                Ui.col("Ngày sinh", 90, Ui.date("dateOfBirth")),
                Ui.col("Giới tính", 70, n -> enumLabel(GENDERS, n.path("gender").asText())),
                Ui.col("CCCD", 110, Ui.text("nationalId")),
                Ui.col("Căn hộ", 80, Ui.text("unitCode")),
                Ui.col("Hộ", 90, Ui.text("householdCode")),
                Ui.col("Quan hệ", 90, Ui.text("relationshipToHead")),
                Ui.col("Cư trú", 90, n -> enumLabel(RESIDENCE, n.path("residenceType").asText())),
                Ui.col("Trạng thái", 90, Ui.text("lifecycleStatus"))),
                page -> () -> {
                    Map<String, Object> q = residentQuery(name, nid, unit, life);
                    q.put("page", page);
                    q.put("size", 20);
                    return session.api().get("/api/v1/hom/residents", q);
                });
        Button search = new Button("Tìm");
        search.setDefaultButton(true);
        search.setOnAction(e -> {
            if (validNationalIdFilter(nid)) pane.search();
        });
        Button exportResidents = new Button("Xuất Excel");
        exportResidents.setOnAction(e -> {
            if (validNationalIdFilter(nid)) {
                downloadXlsx("Lưu danh sách nhân khẩu", "danh-sach-nhan-khau.xlsx",
                        "/api/v1/hom/residents/export", residentQuery(name, nid, unit, life));
            }
        });
        Button edit = action("Sửa thông tin", () -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            FormDialog.show("Sửa nhân khẩu " + sel.path("fullName").asText(), List.of(
                    Field.text("fullName", "Họ tên").required().value(sel.path("fullName").asText()),
                    Field.date("dateOfBirth", "Ngày sinh").required().value(sel.path("dateOfBirth").asText()),
                    Field.combo("gender", "Giới tính", GENDERS).required().value(sel.path("gender").asText()),
                    Field.text("phone", "Số điện thoại").value(sel.path("phone").asText("")).pattern(PHONE_RE, "phải đúng 10 chữ số"),
                    Field.text("hometown", "Quê quán").value(sel.path("hometown").asText("")),
                    Field.text("occupation", "Nghề nghiệp").value(sel.path("occupation").asText("")),
                    Field.text("relationshipToHead", "Quan hệ với chủ hộ").value(sel.path("relationshipToHead").asText(""))
            )).ifPresent(b -> Ui.async(() -> session.api().put("/api/v1/hom/residents/" + sel.path("id").asLong(), b), r -> {
                Ui.info("Cập nhật nhân khẩu thành công");
                pane.reload();
            }));
        });
        pane.setToolbar(new HBox(8, name, nid, unit, life, search, new Separator(), edit, exportResidents));
        pane.setPadding(new Insets(12));
        pane.search();
        return pane;
    }

    private static boolean validNationalIdFilter(TextField nid) {
        String v = nid.getText().trim();
        if (!v.isEmpty() && !v.matches("\\d{9}|\\d{12}")) {
            Ui.error("CCCD/CMND phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)");
            return false;
        }
        return true;
    }

    private static Map<String, Object> residentQuery(TextField name, TextField nid, TextField unit, ComboBox<Option> life) {
        Map<String, Object> q = new LinkedHashMap<>();
        q.put("fullName", name.getText().trim());
        q.put("nationalId", nid.getText().trim());
        q.put("unitCode", unit.getText().trim());
        q.put("lifecycleStatus", life.getValue() == null ? null : life.getValue().value());
        return q;
    }
}
