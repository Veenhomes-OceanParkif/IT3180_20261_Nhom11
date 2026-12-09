package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.FormDialog.Field;
import com.bluemoon.desktop.ui.FormDialog.Option;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;
import java.util.*;

/**
 * HOM: Căn hộ, Chủ sở hữu/Thuê, Hộ gia đình, Nhân khẩu, Tạm trú/Tạm vắng, Lịch sử biến động & Cảnh báo hết hạn (UC-HOM-001..009).
 * Chỉ RESIDENT_MANAGER được thao tác ghi, xem lịch sử biến động và cảnh báo hết hạn; ADMIN và ACCOUNTANT chỉ xem/xuất.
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
    private static final String NID_RE = "\\d{9}|\\d{12}";

    private final Session session;
    private final boolean canWrite;
    private final HomHistoryPane historyPane;
    private final Tab historyTab;

    public HomView(Session session) {
        this.session = session;
        this.canWrite = session.canWriteHom();
        setTabClosingPolicy(TabClosingPolicy.UNAVAILABLE);
        if (canWrite) {
            this.historyPane = new HomHistoryPane(session);
            this.historyTab = new Tab("Lịch sử biến động", historyPane);
        } else {
            this.historyPane = null;
            this.historyTab = null;
        }
        getTabs().addAll(
                new Tab("Căn hộ", unitsPane()),
                new Tab("Hộ gia đình", householdsPane()),
                new Tab("Nhân khẩu", residentsPane()));
        if (historyTab != null) {
            getTabs().add(historyTab);
            getTabs().add(new Tab("Cảnh báo hết hạn", new HomAlertsPane(session)));
        }
    }

    private void openHouseholdHistory(long householdId) {
        if (historyTab != null && historyPane != null) {
            getSelectionModel().select(historyTab);
            historyPane.openForHousehold(householdId);
        }
    }

    private void openResidentHistory(long residentId) {
        if (historyTab != null && historyPane != null) {
            getSelectionModel().select(historyTab);
            historyPane.openForResident(residentId);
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

    // ================================================================== Căn hộ (UC-HOM-001, UC-HOM-002, UC-HOM-007)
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
                Ui.col("ID", 55, Ui.text("id")),
                Ui.col("Mã căn hộ", 95, Ui.text("unitCode")),
                Ui.col("Loại", 90, n -> enumLabel(UNIT_TYPES, n.path("unitType").asText())),
                Ui.col("Tầng", 55, Ui.text("floorNumber")),
                Ui.col("Diện tích (m²)", 100, Ui.text("areaM2")),
                Ui.col("Cư trú", 110, Ui.text("occupancyStatus")),
                Ui.col("Hộ hiện tại", 105, Ui.text("currentHouseholdCode")),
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
        Button parties = new Button("Chủ sở hữu / Thuê");
        parties.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel != null) HomDialogs.showUnitPartiesDialog(session, canWrite, sel);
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
                String warn = r.path("warning").asText("");
                Ui.info("Cập nhật căn hộ thành công" + (warn.isBlank() ? "" : "\n\n" + warn));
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

        HBox filterBar = new HBox(8, keyword, floor, type, occ, inactive, search);
        HBox actionBar = new HBox(8, detail, parties, add, edit, off, export);
        pane.setToolbar(new VBox(6, filterBar, actionBar));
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
        FileChooser fc = new FileChooser();
        fc.setTitle("Lưu danh sách căn hộ");
        fc.setInitialFileName("danh-sach-can-ho.xlsx");
        File file = fc.showSaveDialog(getScene().getWindow());
        if (file == null) return;
        Map<String, Object> q = unitQuery(keyword, floor, type, occ, inactive, 0);
        q.remove("page");
        q.remove("size");
        Ui.async(() -> session.api().download("/api/v1/hom/units/export", q), bytes -> {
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
              .append(" (ID: ").append(u.path("id").asText()).append(')')
              .append(" - tầng ").append(u.path("floorNumber").asText())
              .append(", ").append(u.path("areaM2").asText()).append(" m²\n")
              .append("Cư trú: ").append(u.path("occupancyStatus").asText("")).append('\n');

            String hhCode = u.path("currentHouseholdCode").asText("");
            String headName = u.path("currentHeadName").asText("");
            if (hhCode.isBlank() && u.has("currentHousehold") && !u.path("currentHousehold").isNull()) {
                hhCode = u.path("currentHousehold").path("householdCode").asText("");
                headName = u.path("currentHousehold").path("currentHeadName").asText("");
            }
            if (!hhCode.isBlank()) {
                sb.append("Hộ hiện tại: ").append(hhCode)
                  .append(" - chủ hộ: ").append(headName.isBlank() ? "(thiếu chủ hộ)" : headName).append('\n');
            }

            sb.append("\nChủ sở hữu / đại diện thuê đang hiệu lực:\n");
            if (u.path("activeParties").isEmpty()) sb.append("  (chưa có)\n");
            for (JsonNode p : u.path("activeParties")) {
                sb.append("  - ").append("OWNER".equals(p.path("partyRole").asText()) ? "Chủ sở hữu" : "Đại diện thuê")
                  .append(": ").append(p.path("fullName").asText());
                String phone = p.path("phone").asText("");
                if (!phone.isBlank()) sb.append(" | SĐT: ").append(Ui.phone(phone));
                String email = p.path("email").asText("");
                if (!email.isBlank()) sb.append(" | Email: ").append(email);
                sb.append(" (từ ").append(Ui.dmy(p.path("validFrom").asText()));
                String validTo = p.path("validTo").asText("");
                if (!validTo.isBlank()) sb.append(" đến ").append(Ui.dmy(validTo));
                sb.append(")\n");
            }
            String warning = u.path("warning").asText("");
            if (!warning.isBlank()) sb.append("\n").append(warning);

            TextArea ta = new TextArea(sb.toString());
            ta.setEditable(false);
            ta.setWrapText(true);
            ta.setPrefSize(540, 320);
            Dialog<Void> d = new Dialog<>();
            d.setTitle("Chi tiết căn hộ " + u.path("unitCode").asText(""));
            d.getDialogPane().setContent(ta);
            d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            d.showAndWait();
        });
    }

    // ================================================================== Hộ gia đình (UC-HOM-003, UC-HOM-004, UC-HOM-007)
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
                Ui.col("ID", 55, Ui.text("id")),
                Ui.col("Mã hộ", 95, Ui.text("householdCode")),
                Ui.col("Căn hộ", 80, Ui.text("unitCode")),
                Ui.col("Tầng", 55, Ui.text("floorNumber")),
                Ui.col("Chủ hộ", 165, n -> n.path("missingHead").asBoolean(false)
                        ? "⚠ Thiếu chủ hộ" : n.path("currentHeadName").asText("")),
                Ui.col("SĐT chủ hộ", 105, n -> Ui.phone(n.path("currentHeadPhone").asText(""))),
                Ui.col("Số TV", 65, Ui.text("activeMemberCount")),
                Ui.col("Bắt đầu", 90, Ui.date("startedOn")),
                Ui.col("Kết thúc", 90, Ui.date("endedOn")),
                Ui.col("Trạng thái", 95, n -> "ACTIVE".equals(n.path("status").asText()) ? "Đang cư trú" : "Đã kết thúc")),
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
        Button edit = action("Sửa hộ", () -> {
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
        Button editHead = action("Cập nhật chủ hộ", () -> {
            JsonNode sel = pane.requireSelection();
            if (sel != null) updateHouseholdHead(sel.path("id").asLong(), pane);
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
                    Ui.info("Đã kết thúc cư trú" + (w.isBlank() ? "" : "\n\n" + w));
                    pane.reload();
                });
            });
        });
        Button history = action("Lịch sử biến động", () -> {
            JsonNode sel = pane.requireSelection();
            if (sel != null) openHouseholdHistory(sel.path("id").asLong());
        });

        HBox filterBar = new HBox(8, keyword, unitCode, status, search);
        HBox actionBar = new HBox(8, detail, add, edit, editHead, end, history);
        pane.setToolbar(new VBox(6, filterBar, actionBar));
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
                        .pattern(NID_RE, "phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)"),
                Field.text("headPhone", "SĐT chủ hộ").required().pattern(PHONE_RE, "phải đúng 10 chữ số"),
                Field.text("headEmail", "Email chủ hộ"),
                Field.text("headHometown", "Quê quán"),
                Field.text("headOccupation", "Nghề nghiệp")
        )).ifPresent(f -> {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("unitId", f.get("unitId"));
            body.put("householdCode", f.get("householdCode"));
            body.put("startedOn", f.get("startedOn"));
            body.put("head", extractHeadMap(f));
            if (!Ui.confirm("Xác nhận tạo hộ gia đình mới?")) return;
            Ui.async(() -> session.api().post("/api/v1/hom/households", body), r -> {
                Ui.info("Tạo hộ gia đình thành công");
                pane.reload();
            });
        });
    }

    /** UC-HOM-003 LC1: Cập nhật thông tin hộ và thông tin liên hệ/nhân thân của chủ hộ hiện tại. */
    private void updateHouseholdHead(long householdId, PagedPane pane) {
        Ui.async(() -> session.api().get("/api/v1/hom/households/" + householdId, null), h -> {
            JsonNode headNode = null;
            long headId = h.path("currentHeadResidentId").asLong(-1);
            for (JsonNode m : h.path("members")) {
                if (m.path("head").asBoolean(false) || (headId > 0 && m.path("id").asLong() == headId)) {
                    headNode = m;
                    break;
                }
            }
            if (headNode == null) {
                Ui.info("Hộ hiện chưa có chủ hộ hiệu lực. Vui lòng mở 'Chi tiết / thành viên' -> 'Đổi chủ hộ' để chỉ định chủ hộ mới.");
                return;
            }
            FormDialog.show("Cập nhật chủ hộ – Hộ " + h.path("householdCode").asText(), List.of(
                    Field.text("householdCode", "Mã hộ gia đình").required().value(h.path("householdCode").asText("")),
                    Field.date("startedOn", "Ngày bắt đầu cư trú").required().value(h.path("startedOn").asText("")),
                    Field.text("headFullName", "Họ tên chủ hộ").required().value(headNode.path("fullName").asText("")),
                    Field.date("headDateOfBirth", "Ngày sinh chủ hộ").required().value(headNode.path("dateOfBirth").asText("")),
                    Field.combo("headGender", "Giới tính chủ hộ", GENDERS).required().value(headNode.path("gender").asText("")),
                    Field.text("headNationalId", "CCCD/CMND chủ hộ").required()
                            .value(headNode.path("nationalId").asText(""))
                            .pattern(NID_RE, "phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)"),
                    Field.text("headPhone", "SĐT chủ hộ").required()
                            .value(headNode.path("phone").asText(""))
                            .pattern(PHONE_RE, "phải đúng 10 chữ số"),
                    Field.text("headEmail", "Email chủ hộ").value(headNode.path("email").asText("")),
                    Field.text("headHometown", "Quê quán").value(headNode.path("hometown").asText("")),
                    Field.text("headOccupation", "Nghề nghiệp").value(headNode.path("occupation").asText(""))
            )).ifPresent(f -> {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("householdCode", f.get("householdCode"));
                body.put("startedOn", f.get("startedOn"));
                body.put("head", extractHeadMap(f));
                Ui.async(() -> session.api().put("/api/v1/hom/households/" + householdId, body), r -> {
                    Ui.info("Cập nhật thông tin hộ và chủ hộ thành công");
                    pane.reload();
                });
            });
        });
    }

    private static Map<String, Object> extractHeadMap(Map<String, Object> f) {
        Map<String, Object> head = new LinkedHashMap<>();
        head.put("fullName", f.get("headFullName"));
        head.put("dateOfBirth", f.get("headDateOfBirth"));
        head.put("gender", f.get("headGender"));
        head.put("nationalId", f.get("headNationalId"));
        for (String k : new String[]{"Phone:phone", "Email:email", "Hometown:hometown", "Occupation:occupation"}) {
            String[] p = k.split(":");
            if (f.get("head" + p[0]) != null) head.put(p[1], f.get("head" + p[0]));
        }
        return head;
    }

    private void showHouseholdDetail(long id, PagedPane parent) {
        TableView<JsonNode> members = new TableView<>();
        members.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        members.setPlaceholder(new Label("Chưa có thành viên"));
        members.getColumns().addAll(List.of(
                Ui.col("ID", 50, Ui.text("id")),
                Ui.col("Họ tên", 150, Ui.text("fullName")),
                Ui.col("Quan hệ", 85, Ui.text("relationshipToHead")),
                Ui.col("Ngày sinh", 85, Ui.date("dateOfBirth")),
                Ui.col("CCCD", 105, Ui.text("nationalId")),
                Ui.col("SĐT", 95, n -> Ui.phone(n.path("phone").asText(""))),
                Ui.col("Email", 130, Ui.text("email")),
                Ui.col("Cư trú", 85, n -> enumLabel(RESIDENCE, n.path("residenceType").asText())),
                Ui.col("Trạng thái", 85, Ui.text("lifecycleStatus")),
                Ui.col("Chủ hộ", 55, n -> n.path("head").asBoolean() ? "✔" : "")));
        members.setPrefSize(920, 300);

        TableView<JsonNode> headHistory = new TableView<>();
        headHistory.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        headHistory.setPlaceholder(new Label("Chưa có lịch sử thay đổi chủ hộ"));
        headHistory.getColumns().addAll(List.of(
                Ui.col("Chủ hộ", 180, Ui.text("residentName")),
                Ui.col("Từ ngày", 100, Ui.date("fromDate")),
                Ui.col("Đến ngày", 100, n -> {
                    String to = n.path("toDate").asText("");
                    return to.isBlank() ? "Hiện tại" : Ui.dmy(to);
                }),
                Ui.col("Người thực hiện", 130, Ui.text("changedBy")),
                Ui.col("Lý do", 280, Ui.text("reason"))));
        headHistory.setPrefSize(920, 300);

        Label title = new Label("Đang tải chi tiết hộ gia đình...");
        title.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");

        Label warnBanner = new Label();
        warnBanner.setWrapText(true);
        warnBanner.setStyle("-fx-background-color: #fff7ed; -fx-border-color: #fb923c; -fx-border-radius: 4;"
                + " -fx-background-radius: 4; -fx-text-fill: #c2410c; -fx-padding: 6 10; -fx-font-weight: bold;");
        warnBanner.setVisible(false);
        warnBanner.setManaged(false);

        final JsonNode[] currentHolder = new JsonNode[1];
        Runnable reloadDetail = () -> Ui.async(() -> session.api().get("/api/v1/hom/households/" + id, null), h -> {
            currentHolder[0] = h;
            boolean missingHead = h.path("missingHead").asBoolean(false);
            String headText = missingHead ? "⚠ THIẾU CHỦ HỘ" : h.path("currentHeadName").asText("(chưa có)");
            String headPhone = h.path("currentHeadPhone").asText("");
            String headEmail = h.path("currentHeadEmail").asText("");
            StringBuilder titleSb = new StringBuilder();
            titleSb.append("Hộ ").append(h.path("householdCode").asText())
                   .append(" (ID: ").append(h.path("id").asText()).append(')')
                   .append(" – Căn ").append(h.path("unitCode").asText())
                   .append(" – Chủ hộ: ").append(headText);
            if (!missingHead && !headPhone.isBlank()) titleSb.append(" | SĐT: ").append(Ui.phone(headPhone));
            if (!missingHead && !headEmail.isBlank()) titleSb.append(" | Email: ").append(headEmail);
            title.setText(titleSb.toString());

            String warning = h.path("warning").asText("");
            if (warning.isBlank() && missingHead) {
                warning = "Cảnh báo: Hộ gia đình hiện đang ở trạng thái 'thiếu chủ hộ' (UC-HOM-004 LC1). Vui lòng chọn một thành viên và bấm 'Đổi chủ hộ' để chỉ định chủ hộ mới.";
            }
            warnBanner.setText(warning);
            boolean showWarn = !warning.isBlank();
            warnBanner.setVisible(showWarn);
            warnBanner.setManaged(showWarn);

            members.getItems().setAll(Ui.list(h.path("members")));
            headHistory.getItems().setAll(Ui.list(h.path("headHistory")));
        });

        Button refresh = new Button("Tải lại");
        refresh.setOnAction(e -> reloadDetail.run());
        Button addRes = action("Thêm nhân khẩu", () -> addResident(id, reloadDetail));
        Button changeHeadBtn = action("Đổi chủ hộ", () -> {
            if (currentHolder[0] != null) {
                changeHead(currentHolder[0], members.getSelectionModel().getSelectedItem(), reloadDetail);
            }
        });
        Button vacateHeadBtn = action("Kết thúc vai trò chủ hộ", () -> {
            if (currentHolder[0] != null) vacateHead(currentHolder[0], reloadDetail);
        });
        Button tempRecords = new Button("Tạm trú / Tạm vắng");
        tempRecords.setOnAction(e -> HomDialogs.showTemporaryRecordsDialog(
                session, canWrite, members.getSelectionModel().getSelectedItem(), reloadDetail));
        Button transfer = action("Chuyển hộ", () -> HomDialogs.transferResidentDialog(
                session, members.getSelectionModel().getSelectedItem(), reloadDetail));
        Button lifecycleBtn = action("Chuyển đi / qua đời", () -> HomDialogs.lifecycleDialog(
                session, members.getSelectionModel().getSelectedItem(), reloadDetail));

        TabPane detailTabs = new TabPane(
                new Tab("Thành viên", members),
                new Tab("Lịch sử chủ hộ", headHistory));
        detailTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        HBox bar = new HBox(8, refresh, new Separator(), addRes, changeHeadBtn, vacateHeadBtn,
                tempRecords, transfer, lifecycleBtn);
        VBox top = new VBox(8, title, warnBanner, bar);
        BorderPane.setMargin(top, new Insets(0, 0, 8, 0));

        BorderPane bp = new BorderPane(detailTabs);
        bp.setTop(top);
        bp.setPadding(new Insets(10));

        reloadDetail.run();

        Dialog<Void> d = new Dialog<>();
        d.setResizable(true);
        d.setTitle("Chi tiết hộ gia đình");
        d.getDialogPane().setContent(bp);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        d.showAndWait();
        parent.reload();
    }

    private void addResident(long householdId, Runnable done) {
        FormDialog.show("Thêm nhân khẩu vào hộ", List.of(
                Field.text("fullName", "Họ tên").required(),
                Field.date("dateOfBirth", "Ngày sinh").required(),
                Field.combo("gender", "Giới tính", GENDERS).required(),
                Field.text("nationalId", "CCCD/CMND (có thể để trống với trẻ nhỏ)")
                        .pattern(NID_RE, "phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)"),
                Field.text("relationshipToHead", "Quan hệ với chủ hộ").required(),
                Field.combo("residenceType", "Loại cư trú", RESIDENCE).required().value("PERMANENT_RESIDENCE"),
                Field.text("phone", "Số điện thoại").pattern(PHONE_RE, "phải đúng 10 chữ số"),
                Field.text("email", "Email"),
                Field.text("hometown", "Quê quán"),
                Field.text("occupation", "Nghề nghiệp"),
                Field.date("joinedOn", "Ngày vào hộ")
        )).ifPresent(b -> {
            if (!HomDialogs.collectTemporaryDetailsIfNeeded(b)) return;
            Ui.async(() -> session.api().post("/api/v1/hom/households/" + householdId + "/residents", b), r -> {
                Ui.info("Thêm nhân khẩu thành công");
                done.run();
            });
        });
    }

    private void changeHead(JsonNode household, JsonNode member, Runnable done) {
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
                    r -> {
                        Ui.info("Đã đổi chủ hộ thành công");
                        done.run();
                    });
        });
    }

    /** UC-HOM-004 LC1: Kết thúc vai trò chủ hộ khi chưa có người thay thế, để hộ ở trạng thái 'thiếu chủ hộ'. */
    private void vacateHead(JsonNode household, Runnable done) {
        if (household.path("missingHead").asBoolean(false)) {
            Ui.info("Hộ hiện đã ở trạng thái thiếu chủ hộ.");
            return;
        }
        FormDialog.show("Kết thúc vai trò chủ hộ – Hộ " + household.path("householdCode").asText(), List.of(
                Field.date("effectiveDate", "Ngày hiệu lực").required(),
                Field.text("reason", "Lý do kết thúc vai trò chủ hộ")
        )).ifPresent(f -> {
            if (!Ui.confirm("Hộ " + household.path("householdCode").asText()
                    + " sẽ tạm ở trạng thái 'thiếu chủ hộ' cho đến khi chỉ định chủ hộ mới.\nBạn có chắc chắn muốn tiếp tục?")) {
                return;
            }
            Map<String, Object> body = new LinkedHashMap<>(f);
            body.put("confirmWithoutNewHead", true);
            Ui.async(() -> session.api().post("/api/v1/hom/households/" + household.path("id").asLong() + "/change-head", body),
                    r -> {
                        String warn = r.path("warning").asText("");
                        Ui.info("Đã kết thúc vai trò chủ hộ" + (warn.isBlank() ? "" : "\n\n" + warn));
                        done.run();
                    });
        });
    }

    // ================================================================== Nhân khẩu (UC-HOM-005, UC-HOM-006, UC-HOM-007)
    private Node residentsPane() {
        TextField name = new TextField();
        name.setPromptText("Họ tên");
        TextField nid = new TextField();
        nid.setPromptText("CCCD (9 hoặc 12 số)");
        TextField unit = new TextField();
        unit.setPromptText("Mã căn hộ");
        unit.setPrefWidth(95);
        ComboBox<Option> life = new ComboBox<>();
        life.getItems().addAll(new Option(null, "Tất cả trạng thái"), new Option("ACTIVE", "Đang cư trú"),
                new Option("MOVED_OUT", "Đã chuyển đi"), new Option("DECEASED", "Đã qua đời"));
        life.getSelectionModel().selectFirst();
        ComboBox<Option> resType = new ComboBox<>();
        resType.getItems().add(new Option(null, "Tất cả cư trú"));
        resType.getItems().addAll(RESIDENCE);
        resType.getSelectionModel().selectFirst();

        PagedPane pane = new PagedPane(List.of(
                Ui.col("ID", 50, Ui.text("id")),
                Ui.col("Họ tên", 150, Ui.text("fullName")),
                Ui.col("Ngày sinh", 85, Ui.date("dateOfBirth")),
                Ui.col("Giới tính", 65, n -> enumLabel(GENDERS, n.path("gender").asText())),
                Ui.col("CCCD", 105, Ui.text("nationalId")),
                Ui.col("SĐT", 95, n -> Ui.phone(n.path("phone").asText(""))),
                Ui.col("Email", 130, Ui.text("email")),
                Ui.col("Căn hộ", 75, Ui.text("unitCode")),
                Ui.col("Hộ", 85, Ui.text("householdCode")),
                Ui.col("Quan hệ", 85, Ui.text("relationshipToHead")),
                Ui.col("Cư trú", 85, n -> enumLabel(RESIDENCE, n.path("residenceType").asText())),
                Ui.col("Trạng thái", 85, Ui.text("lifecycleStatus"))),
                page -> () -> {
                    Map<String, Object> q = new LinkedHashMap<>();
                    q.put("fullName", name.getText().trim());
                    q.put("nationalId", nid.getText().trim());
                    q.put("unitCode", unit.getText().trim());
                    q.put("lifecycleStatus", life.getValue() == null ? null : life.getValue().value());
                    q.put("residenceType", resType.getValue() == null ? null : resType.getValue().value());
                    q.put("page", page);
                    q.put("size", 20);
                    return session.api().get("/api/v1/hom/residents", q);
                });

        Button search = new Button("Tìm");
        search.setDefaultButton(true);
        search.setOnAction(e -> {
            String v = nid.getText().trim();
            if (!v.isEmpty() && !v.matches(NID_RE)) {
                Ui.error("CCCD/CMND phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)");
                return;
            }
            pane.search();
        });
        Button edit = action("Sửa thông tin", () -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            FormDialog.show("Sửa nhân khẩu " + sel.path("fullName").asText(), List.of(
                    Field.text("fullName", "Họ tên").required().value(sel.path("fullName").asText()),
                    Field.date("dateOfBirth", "Ngày sinh").required().value(sel.path("dateOfBirth").asText()),
                    Field.combo("gender", "Giới tính", GENDERS).required().value(sel.path("gender").asText()),
                    Field.text("nationalId", "CCCD/CMND").value(sel.path("nationalId").asText(""))
                            .pattern(NID_RE, "phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)"),
                    Field.text("phone", "Số điện thoại").value(sel.path("phone").asText(""))
                            .pattern(PHONE_RE, "phải đúng 10 chữ số"),
                    Field.text("email", "Email").value(sel.path("email").asText("")),
                    Field.text("hometown", "Quê quán").value(sel.path("hometown").asText("")),
                    Field.text("occupation", "Nghề nghiệp").value(sel.path("occupation").asText("")),
                    Field.text("relationshipToHead", "Quan hệ với chủ hộ").value(sel.path("relationshipToHead").asText(""))
            )).ifPresent(b -> Ui.async(() -> session.api().put("/api/v1/hom/residents/" + sel.path("id").asLong(), b), r -> {
                Ui.info("Cập nhật nhân khẩu thành công");
                pane.reload();
            }));
        });
        Button tempRecords = new Button("Tạm trú / Tạm vắng");
        tempRecords.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel != null) HomDialogs.showTemporaryRecordsDialog(session, canWrite, sel, pane::reload);
        });
        Button transfer = action("Chuyển hộ", () -> {
            JsonNode sel = pane.requireSelection();
            if (sel != null) HomDialogs.transferResidentDialog(session, sel, pane::reload);
        });
        Button lifecycleBtn = action("Chuyển đi / qua đời", () -> {
            JsonNode sel = pane.requireSelection();
            if (sel != null) HomDialogs.lifecycleDialog(session, sel, pane::reload);
        });
        Button history = action("Lịch sử biến động", () -> {
            JsonNode sel = pane.requireSelection();
            if (sel != null) openResidentHistory(sel.path("id").asLong());
        });

        HBox filterBar = new HBox(8, name, nid, unit, life, resType, search);
        HBox actionBar = new HBox(8, edit, tempRecords, transfer, lifecycleBtn, history);
        pane.setToolbar(new VBox(6, filterBar, actionBar));
        pane.setPadding(new Insets(12));
        pane.search();
        return pane;
    }
}
