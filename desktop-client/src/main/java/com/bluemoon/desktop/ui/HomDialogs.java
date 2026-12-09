package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.ApiException;
import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.FormDialog.Field;
import com.bluemoon.desktop.ui.FormDialog.Option;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Các hộp thoại nghiệp vụ chuyên sâu cho module HOM trên JavaFX Desktop:
 *  - UC-HOM-002: Quản lý chủ sở hữu & người đại diện thuê (UnitParty)
 *  - UC-HOM-004 LC1 & UC-HOM-005 LC2/LC3: Chuyển đi / qua đời, chuyển hộ, xác nhận hộ tạm thiếu chủ hộ
 *  - UC-HOM-006: Quản lý tạm trú / tạm vắng (ghi nhận, gia hạn, kết thúc sớm, ngày về thực tế)
 */
final class HomDialogs {

    private static final String PHONE_RE = "\\d{10}";
    private static final String NID_RE = "\\d{9}|\\d{12}";
    private static final List<Option> PARTY_ROLES = List.of(
            new Option("OWNER", "Chủ sở hữu (OWNER)"),
            new Option("TENANT_REPRESENTATIVE", "Người đại diện thuê (TENANT_REPRESENTATIVE)")
    );
    private static final List<Option> RESIDENCE_LABELS = List.of(
            new Option("PERMANENT_RESIDENCE", "Thường trú"),
            new Option("TEMPORARY_RESIDENCE", "Tạm trú"),
            new Option("TEMPORARY_ABSENCE", "Tạm vắng")
    );

    private HomDialogs() {}

    // ========================================================= UC-HOM-002: Chủ sở hữu / Đại diện thuê
    static void showUnitPartiesDialog(Session session, boolean canWrite, JsonNode unit) {
        long unitId = unit.path("id").asLong();
        String unitCode = unit.path("unitCode").asText("");

        TableView<JsonNode> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("Chưa có bản ghi chủ sở hữu / người đại diện thuê"));
        table.getColumns().addAll(List.of(
                Ui.col("Vai trò", 145, n -> "OWNER".equals(n.path("partyRole").asText())
                        ? "Chủ sở hữu" : "Đại diện thuê"),
                Ui.col("Họ tên", 160, Ui.text("fullName")),
                Ui.col("CCCD/CMND", 110, Ui.text("nationalId")),
                Ui.col("SĐT", 105, n -> Ui.phone(n.path("phone").asText(""))),
                Ui.col("Email", 150, Ui.text("email")),
                Ui.col("Hiệu lực từ", 90, Ui.date("validFrom")),
                Ui.col("Hiệu lực đến", 90, n -> {
                    String to = n.path("validTo").asText("");
                    return to.isBlank() ? "Hiện tại" : Ui.dmy(to);
                }),
                Ui.col("Trạng thái", 95, n -> n.path("active").asBoolean() ? "Đang hiệu lực" : "Hết/Chưa HL")
        ));
        table.setPrefSize(860, 320);

        Runnable reload = () -> Ui.async(
                () -> session.api().get("/api/v1/hom/units/" + unitId + "/parties", null),
                arr -> table.getItems().setAll(Ui.list(arr)));

        Button refresh = new Button("Tải lại");
        refresh.setOnAction(e -> reload.run());

        Button add = writeBtn(canWrite, "Thêm chủ sở hữu / thuê", () -> FormDialog.show(
                "Thêm chủ sở hữu / người đại diện thuê – Căn " + unitCode,
                List.of(
                        Field.combo("partyRole", "Vai trò", PARTY_ROLES).required().value("OWNER"),
                        Field.text("fullName", "Họ tên").required(),
                        Field.text("nationalId", "CCCD/CMND").pattern(NID_RE, "phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)"),
                        Field.text("phone", "Số điện thoại").pattern(PHONE_RE, "phải đúng 10 chữ số"),
                        Field.text("email", "Email"),
                        Field.date("validFrom", "Hiệu lực từ ngày").required(),
                        Field.date("validTo", "Hiệu lực đến ngày (để trống nếu chưa kết thúc)")
                )).ifPresent(body -> {
            if (!Ui.confirm("Xác nhận ghi nhận chủ sở hữu / đại diện thuê cho căn hộ " + unitCode + "?")) return;
            Ui.async(() -> session.api().post("/api/v1/hom/units/" + unitId + "/parties", body), r -> {
                Ui.info("Ghi nhận chủ sở hữu / đại diện thuê thành công");
                reload.run();
            });
        }));

        Button edit = writeBtn(canWrite, "Sửa", () -> {
            JsonNode sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) {
                Ui.info("Vui lòng chọn một bản ghi");
                return;
            }
            FormDialog.show("Cập nhật " + sel.path("fullName").asText(), List.of(
                    Field.combo("partyRole", "Vai trò", PARTY_ROLES).required().value(sel.path("partyRole").asText()),
                    Field.text("fullName", "Họ tên").required().value(sel.path("fullName").asText()),
                    Field.text("nationalId", "CCCD/CMND").value(unmasked(sel.path("nationalId").asText("")))
                            .pattern(NID_RE, "phải đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)"),
                    Field.text("phone", "Số điện thoại").value(sel.path("phone").asText(""))
                            .pattern(PHONE_RE, "phải đúng 10 chữ số"),
                    Field.text("email", "Email").value(sel.path("email").asText("")),
                    Field.date("validFrom", "Hiệu lực từ ngày").required().value(sel.path("validFrom").asText("")),
                    Field.date("validTo", "Hiệu lực đến ngày").value(sel.path("validTo").asText(""))
            )).ifPresent(body -> Ui.async(
                    () -> session.api().put("/api/v1/hom/unit-parties/" + sel.path("id").asLong(), body),
                    r -> {
                        Ui.info("Cập nhật thông tin thành công");
                        reload.run();
                    }));
        });

        Button end = writeBtn(canWrite, "Kết thúc hiệu lực", () -> {
            JsonNode sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) {
                Ui.info("Vui lòng chọn một bản ghi");
                return;
            }
            FormDialog.show("Kết thúc hiệu lực – " + sel.path("fullName").asText(), List.of(
                    Field.date("validTo", "Ngày kết thúc hiệu lực").required()
            )).ifPresent(body -> {
                if (!Ui.confirm("Xác nhận kết thúc hiệu lực bản ghi này?")) return;
                Ui.async(() -> session.api().patch("/api/v1/hom/unit-parties/" + sel.path("id").asLong() + "/end", body),
                        r -> {
                            Ui.info("Đã kết thúc hiệu lực");
                            reload.run();
                        });
            });
        });

        BorderPane bp = new BorderPane(table);
        HBox bar = new HBox(8, refresh, new Separator(), add, edit, end);
        bar.setPadding(new Insets(0, 0, 8, 0));
        bp.setTop(bar);
        bp.setPadding(new Insets(12));

        reload.run();

        Dialog<Void> d = new Dialog<>();
        d.setResizable(true);
        d.setTitle("Chủ sở hữu & Người đại diện thuê – Căn hộ " + unitCode);
        d.getDialogPane().setContent(bp);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        d.showAndWait();
    }

    // ========================================================= UC-HOM-004 LC1 & UC-HOM-005 LC2: Chuyển đi / Qua đời
    static void lifecycleDialog(Session session, JsonNode member, Runnable onDone) {
        if (member == null) {
            Ui.info("Chọn một nhân khẩu trong danh sách");
            return;
        }
        long residentId = member.path("id").asLong();
        FormDialog.show("Cập nhật trạng thái – " + member.path("fullName").asText(), List.of(
                Field.combo("targetStatus", "Trạng thái mới", List.of(
                        new Option("MOVED_OUT", "Đã chuyển đi (MOVED_OUT)"),
                        new Option("DECEASED", "Đã qua đời (DECEASED)"))).required(),
                Field.date("effectiveDate", "Ngày hiệu lực").required(),
                Field.text("reason", "Lý do"),
                Field.integer("newHeadResidentId", "ID chủ hộ mới (nếu bàn giao đồng thời)"),
                Field.checkbox("confirmWithoutNewHead", "Xác nhận để hộ tạm thiếu chủ hộ (nếu chưa có người thay)")
        )).ifPresent(body -> {
            if (!Ui.confirm("Xác nhận cập nhật trạng thái nhân khẩu " + member.path("fullName").asText() + "?")) return;
            submitHeadAwareAction(session, "/api/v1/hom/residents/" + residentId + "/lifecycle",
                    body, "Đã cập nhật trạng thái nhân khẩu", onDone);
        });
    }

    // ========================================================= UC-HOM-005 LC3 & UC-HOM-004 LC1: Chuyển hộ
    static void transferResidentDialog(Session session, JsonNode resident, Runnable onDone) {
        if (resident == null) {
            Ui.info("Chọn một nhân khẩu trong danh sách");
            return;
        }
        long residentId = resident.path("id").asLong();
        FormDialog.show("Chuyển hộ – " + resident.path("fullName").asText(), List.of(
                Field.integer("targetHouseholdId", "ID hộ gia đình đích").required(),
                Field.date("effectiveDate", "Ngày hiệu lực").required(),
                Field.text("relationshipToHead", "Quan hệ với chủ hộ mới").required(),
                Field.text("reason", "Lý do chuyển hộ"),
                Field.integer("newHeadResidentId", "ID chủ hộ mới của hộ cũ (nếu là chủ hộ)"),
                Field.checkbox("confirmWithoutNewHead", "Xác nhận để hộ cũ tạm thiếu chủ hộ (nếu chưa có người thay)")
        )).ifPresent(body -> {
            if (!Ui.confirm("Xác nhận chuyển nhân khẩu " + resident.path("fullName").asText() + " sang hộ mới?")) return;
            submitHeadAwareAction(session, "/api/v1/hom/residents/" + residentId + "/transfer",
                    body, "Đã chuyển hộ cho nhân khẩu", onDone);
        });
    }

    /**
     * Gửi yêu cầu lifecycle/transfer; nếu gặp 409 cảnh báo thiếu chủ hộ (UC-HOM-004 LC1) khi chưa tích xác nhận,
     * hiển thị hộp thoại cảnh báo để cán bộ xác nhận lại và gửi kèm confirmWithoutNewHead=true.
     */
    private static void submitHeadAwareAction(Session session, String path, Map<String, Object> body,
                                              String successMsg, Runnable onDone) {
        Ui.async(() -> session.api().post(path, body), r -> {
            String warn = r.path("warning").asText("");
            Ui.info(successMsg + (warn.isBlank() ? "" : "\n\n" + warn));
            if (onDone != null) onDone.run();
        }, (ApiException ex) -> {
            boolean alreadyConfirmed = Boolean.TRUE.equals(body.get("confirmWithoutNewHead"));
            if (ex.getStatus() == 409 && !alreadyConfirmed && ex.getMessage().contains("thiếu chủ hộ")) {
                if (Ui.confirm(ex.getMessage() + "\n\nBạn có chắc chắn muốn xác nhận lưu và để hộ tạm ở trạng thái 'thiếu chủ hộ' không?")) {
                    Map<String, Object> retry = new LinkedHashMap<>(body);
                    retry.put("confirmWithoutNewHead", true);
                    submitHeadAwareAction(session, path, retry, successMsg, onDone);
                }
            } else {
                Ui.error(ex.fullMessage());
            }
        });
    }

    // ========================================================= UC-HOM-006: Quản lý Tạm trú / Tạm vắng
    static void showTemporaryRecordsDialog(Session session, boolean canWrite, JsonNode member, Runnable onChanged) {
        if (member == null) {
            Ui.info("Vui lòng chọn một nhân khẩu");
            return;
        }
        long membershipId = member.path("membershipId").asLong(0);
        if (membershipId <= 0) {
            Ui.info("Nhân khẩu hiện không có thông tin cư trú (membership) trong hộ để quản lý tạm trú / tạm vắng");
            return;
        }

        Label header = new Label("Đang tải thông tin tạm trú / tạm vắng...");
        header.setStyle("-fx-font-weight: bold;");

        TableView<JsonNode> trTable = new TableView<>();
        trTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        trTable.setPlaceholder(new Label("Chưa có bản ghi tạm trú"));
        trTable.getColumns().addAll(List.of(
                Ui.col("ID", 55, Ui.text("id")),
                Ui.col("Ngày bắt đầu", 110, Ui.date("startDate")),
                Ui.col("Ngày kết thúc", 110, Ui.date("endDate")),
                Ui.col("Ghi chú", 300, Ui.text("note"))
        ));
        trTable.setPrefSize(660, 220);

        TableView<JsonNode> taTable = new TableView<>();
        taTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        taTable.setPlaceholder(new Label("Chưa có bản ghi tạm vắng"));
        taTable.getColumns().addAll(List.of(
                Ui.col("ID", 55, Ui.text("id")),
                Ui.col("Lý do tạm vắng", 200, Ui.text("reason")),
                Ui.col("Ngày đi", 100, Ui.date("startDate")),
                Ui.col("Dự kiến về", 100, Ui.date("expectedEndDate")),
                Ui.col("Ngày về thực tế", 110, n -> {
                    String act = n.path("actualEndDate").asText("");
                    return act.isBlank() ? "Chưa về" : Ui.dmy(act);
                })
        ));
        taTable.setPrefSize(660, 220);

        Runnable reload = () -> Ui.async(
                () -> session.api().get("/api/v1/hom/memberships/" + membershipId + "/temporary-records", null),
                data -> {
                    String curType = labelOf(RESIDENCE_LABELS, data.path("currentResidenceType").asText(""));
                    header.setText("Nhân khẩu: " + data.path("residentName").asText()
                            + "  |  Loại cư trú hiện tại: " + curType);
                    trTable.getItems().setAll(Ui.list(data.path("temporaryResidences")));
                    taTable.getItems().setAll(Ui.list(data.path("temporaryAbsences")));
                });

        // ---- Tab Tạm trú ----
        Button addTr = writeBtn(canWrite, "Ghi nhận tạm trú (>= 30 ngày)", () -> FormDialog.show(
                "Ghi nhận tạm trú",
                List.of(
                        Field.date("startDate", "Ngày bắt đầu").required(),
                        Field.date("endDate", "Ngày kết thúc (từ 30 ngày)").required(),
                        Field.text("note", "Ghi chú")
                )).ifPresent(body -> Ui.async(
                () -> session.api().post("/api/v1/hom/memberships/" + membershipId + "/temporary-residences", body),
                r -> {
                    Ui.info("Ghi nhận tạm trú thành công");
                    reload.run();
                    if (onChanged != null) onChanged.run();
                })));

        Button editTr = writeBtn(canWrite, "Gia hạn / Kết thúc sớm", () -> {
            JsonNode sel = trTable.getSelectionModel().getSelectedItem();
            if (sel == null) {
                Ui.info("Vui lòng chọn một bản ghi tạm trú");
                return;
            }
            FormDialog.show("Cập nhật tạm trú #" + sel.path("id").asText(), List.of(
                    Field.date("startDate", "Ngày bắt đầu").required().value(sel.path("startDate").asText("")),
                    Field.date("endDate", "Ngày kết thúc").required().value(sel.path("endDate").asText("")),
                    Field.text("note", "Ghi chú").value(sel.path("note").asText("")),
                    Field.checkbox("endEarly", "Kết thúc sớm (trả loại cư trú về Thường trú)")
            )).ifPresent(body -> Ui.async(
                    () -> session.api().put("/api/v1/hom/temporary-residences/" + sel.path("id").asLong(), body),
                    r -> {
                        Ui.info("Cập nhật tạm trú thành công");
                        reload.run();
                        if (onChanged != null) onChanged.run();
                    }));
        });

        BorderPane trPane = new BorderPane(trTable);
        HBox trBar = new HBox(8, addTr, editTr);
        trBar.setPadding(new Insets(8, 0, 8, 0));
        trPane.setTop(trBar);

        // ---- Tab Tạm vắng ----
        Button addTa = writeBtn(canWrite, "Ghi nhận tạm vắng (> 3 tháng)", () -> FormDialog.show(
                "Ghi nhận tạm vắng",
                List.of(
                        Field.text("reason", "Lý do tạm vắng").required(),
                        Field.date("startDate", "Ngày đi").required(),
                        Field.date("expectedEndDate", "Ngày về dự kiến (> 3 tháng)").required()
                )).ifPresent(body -> Ui.async(
                () -> session.api().post("/api/v1/hom/memberships/" + membershipId + "/temporary-absences", body),
                r -> {
                    Ui.info("Ghi nhận tạm vắng thành công");
                    reload.run();
                    if (onChanged != null) onChanged.run();
                })));

        Button editTa = writeBtn(canWrite, "Gia hạn / Ghi nhận ngày về thực tế", () -> {
            JsonNode sel = taTable.getSelectionModel().getSelectedItem();
            if (sel == null) {
                Ui.info("Vui lòng chọn một bản ghi tạm vắng");
                return;
            }
            FormDialog.show("Cập nhật tạm vắng #" + sel.path("id").asText(), List.of(
                    Field.text("reason", "Lý do tạm vắng").value(sel.path("reason").asText("")),
                    Field.date("expectedEndDate", "Ngày về dự kiến").value(sel.path("expectedEndDate").asText("")),
                    Field.date("actualEndDate", "Ngày về thực tế (trả về Thường trú)").value(sel.path("actualEndDate").asText(""))
            )).ifPresent(body -> Ui.async(
                    () -> session.api().put("/api/v1/hom/temporary-absences/" + sel.path("id").asLong(), body),
                    r -> {
                        Ui.info("Cập nhật tạm vắng thành công");
                        reload.run();
                        if (onChanged != null) onChanged.run();
                    }));
        });

        BorderPane taPane = new BorderPane(taTable);
        HBox taBar = new HBox(8, addTa, editTa);
        taBar.setPadding(new Insets(8, 0, 8, 0));
        taPane.setTop(taBar);

        TabPane tabs = new TabPane(new Tab("Tạm trú", trPane), new Tab("Tạm vắng", taPane));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        if ("TEMPORARY_ABSENCE".equals(member.path("recordType").asText(""))) {
            tabs.getSelectionModel().select(1);
        }

        VBox root = new VBox(8, header, tabs);
        root.setPadding(new Insets(12));
        reload.run();

        String displayName = member.path("fullName").asText("");
        if (displayName.isBlank()) displayName = member.path("residentName").asText("");

        Dialog<Void> d = new Dialog<>();
        d.setResizable(true);
        d.setTitle("Quản lý Tạm trú / Tạm vắng – " + displayName);
        d.getDialogPane().setContent(root);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        d.showAndWait();
    }

    /** Nếu user chọn TEMPORARY_RESIDENCE hoặc TEMPORARY_ABSENCE khi thêm nhân khẩu (UC-HOM-005 bước 4), thu thập thông tin bổ sung. */
    static boolean collectTemporaryDetailsIfNeeded(Map<String, Object> residentBody) {
        Object type = residentBody.get("residenceType");
        if ("TEMPORARY_RESIDENCE".equals(type)) {
            var opt = FormDialog.show("Thông tin tạm trú bắt buộc (từ 30 ngày trở lên)", List.of(
                    Field.date("startDate", "Ngày bắt đầu tạm trú").required(),
                    Field.date("endDate", "Ngày kết thúc tạm trú (>= 30 ngày)").required(),
                    Field.text("note", "Ghi chú")
            ));
            if (opt.isEmpty()) return false;
            residentBody.put("temporaryResidence", opt.get());
        } else if ("TEMPORARY_ABSENCE".equals(type)) {
            var opt = FormDialog.show("Thông tin tạm vắng bắt buộc (trên 3 tháng)", List.of(
                    Field.text("reason", "Lý do tạm vắng").required(),
                    Field.date("startDate", "Ngày đi").required(),
                    Field.date("expectedEndDate", "Ngày về dự kiến (> 3 tháng)").required()
            ));
            if (opt.isEmpty()) return false;
            residentBody.put("temporaryAbsence", opt.get());
        }
        return true;
    }

    private static Button writeBtn(boolean canWrite, String text, Runnable action) {
        Button b = new Button(text);
        b.setOnAction(e -> action.run());
        b.setVisible(canWrite);
        b.setManaged(canWrite);
        return b;
    }

    private static String unmasked(String nid) {
        return nid != null && nid.startsWith("*") ? "" : (nid == null ? "" : nid);
    }

    private static String labelOf(List<Option> opts, String val) {
        for (Option o : opts) {
            if (Objects.equals(o.value(), val)) return o.label();
        }
        return val;
    }
}
