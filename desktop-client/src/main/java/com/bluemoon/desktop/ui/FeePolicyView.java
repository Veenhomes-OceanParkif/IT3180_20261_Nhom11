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

import java.util.*;

/**
 * Màn hình Quản lý Chính sách tính phí (UC-FIN-002 – ADMIN cấu hình, ACCOUNTANT tra cứu)
 * và Danh mục Loại khoản thu (UC-FIN-001 – ACCOUNTANT quản lý, ADMIN tra cứu).
 */
public class FeePolicyView extends TabPane {

    private static final List<Option> CATEGORIES = List.of(
            new Option("SERVICE", "Phí dịch vụ (SERVICE)"),
            new Option("MANAGEMENT", "Phí quản lý (MANAGEMENT)"),
            new Option("PARKING", "Phí gửi xe (PARKING)"),
            new Option("DONATION", "Đóng góp tự nguyện (DONATION)"),
            new Option("OTHER", "Khoản thu khác (OTHER)")
    );

    private static final List<Option> METHODS = List.of(
            new Option("PER_AREA", "Theo diện tích căn hộ (PER_AREA)"),
            new Option("FIXED_PER_HOUSEHOLD", "Cố định theo hộ (FIXED_PER_HOUSEHOLD)"),
            new Option("PER_VEHICLE", "Theo phương tiện (PER_VEHICLE)"),
            new Option("MANUAL_AMOUNT", "Nhập trực tiếp khi thu (MANUAL_AMOUNT)")
    );

    private static final List<Option> CYCLES = List.of(
            new Option("MONTHLY", "Hàng tháng (MONTHLY)"),
            new Option("ONE_TIME", "Một lần (ONE_TIME)"),
            new Option("PER_CAMPAIGN", "Theo đợt vận động (PER_CAMPAIGN)")
    );

    private static final List<Option> UNIT_TYPES = List.of(
            new Option(null, "Mọi loại căn hộ"),
            new Option("APARTMENT", "Căn hộ (APARTMENT)"),
            new Option("PENTHOUSE", "Penthouse (PENTHOUSE)"),
            new Option("KIOSK", "Kiot (KIOSK)")
    );

    private final Session session;

    public FeePolicyView(Session session) {
        this.session = session;
        setTabClosingPolicy(TabClosingPolicy.UNAVAILABLE);
        getTabs().addAll(
                new Tab("Chính sách tính phí", policiesPane()),
                new Tab("Loại khoản thu", feeTypesPane())
        );
    }

    // ========================================================= Chính sách tính phí (UC-FIN-002)
    private Node policiesPane() {
        ComboBox<Option> feeTypeFilter = new ComboBox<>();
        feeTypeFilter.setPrefWidth(220);
        feeTypeFilter.getItems().add(new Option(null, "Tất cả loại khoản thu"));
        feeTypeFilter.getSelectionModel().selectFirst();

        ComboBox<Option> unitFilter = new ComboBox<>();
        unitFilter.getItems().addAll(UNIT_TYPES);
        unitFilter.getSelectionModel().selectFirst();

        CheckBox activeOnly = new CheckBox("Chỉ hiện đang hiệu lực");

        PagedPane pane = new PagedPane(List.of(
                Ui.col("ID", 55, Ui.text("id")),
                Ui.col("Mã khoản thu", 95, Ui.text("feeTypeCode")),
                Ui.col("Tên khoản thu", 170, Ui.text("feeTypeName")),
                Ui.col("Phương thức tính", 165, n -> labelOf(METHODS, n.path("calculationMethod").asText(""))),
                Ui.col("Loại xe", 100, n -> {
                    if (!"PER_VEHICLE".equals(n.path("calculationMethod").asText())) return "";
                    return n.path("vehicleTypeCode").asText("Mọi loại xe");
                }),
                Ui.col("Đơn giá (đ)", 110, Ui.text("unitPrice")),
                Ui.col("Chu kỳ", 130, n -> labelOf(CYCLES, n.path("billingCycle").asText(""))),
                Ui.col("Loại Unit", 115, n -> {
                    String ut = n.path("unitType").asText("");
                    return ut.isEmpty() ? "Tất cả" : ut;
                }),
                Ui.col("Hiệu lực từ", 95, Ui.date("effectiveFrom")),
                Ui.col("Hiệu lực đến", 95, n -> {
                    String to = n.path("effectiveTo").asText("");
                    return to.isEmpty() ? "Vô thời hạn" : Ui.dmy(to);
                }),
                Ui.col("Trạng thái", 105, n -> n.path("currentlyEffective").asBoolean() ? "Đang hiệu lực" : "Hết/Chưa HL")),
                page -> () -> {
                    Map<String, Object> q = new LinkedHashMap<>();
                    if (feeTypeFilter.getValue() != null && feeTypeFilter.getValue().value() != null) {
                        q.put("feeTypeId", feeTypeFilter.getValue().value());
                    }
                    if (unitFilter.getValue() != null && unitFilter.getValue().value() != null) {
                        q.put("unitType", unitFilter.getValue().value());
                    }
                    q.put("activeOnly", activeOnly.isSelected());
                    q.put("page", page);
                    q.put("size", 20);
                    return session.api().get("/api/v1/fin/fee-policies", q);
                });

        Runnable reloadFeeTypeOptions = () -> Ui.async(
                () -> session.api().get("/api/v1/fin/fee-types", Map.of("includeInactive", true)),
                arr -> {
                    Object prev = feeTypeFilter.getValue() != null ? feeTypeFilter.getValue().value() : null;
                    feeTypeFilter.getItems().setAll(new Option(null, "Tất cả loại khoản thu"));
                    for (JsonNode ft : Ui.list(arr)) {
                        feeTypeFilter.getItems().add(new Option(
                                ft.path("id").asLong(),
                                ft.path("code").asText() + " - " + ft.path("name").asText()));
                    }
                    feeTypeFilter.getSelectionModel().selectFirst();
                    for (Option o : feeTypeFilter.getItems()) {
                        if (Objects.equals(o.value(), prev)) {
                            feeTypeFilter.setValue(o);
                            break;
                        }
                    }
                });

        Button search = new Button("Tìm");
        search.setDefaultButton(true);
        search.setOnAction(e -> {
            reloadFeeTypeOptions.run();
            pane.search();
        });

        Button add = new Button("Thêm chính sách");
        add.setVisible(session.isAdmin());
        add.setManaged(session.isAdmin());
        add.setOnAction(e -> openCreatePolicyDialog(pane));

        Button end = new Button("Kết thúc hiệu lực");
        end.setVisible(session.isAdmin());
        end.setManaged(session.isAdmin());
        end.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            FormDialog.show("Kết thúc hiệu lực chính sách #" + sel.path("id").asText(), List.of(
                    Field.date("effectiveTo", "Ngày kết thúc hiệu lực").required(),
                    Field.text("note", "Ghi chú").value(sel.path("note").asText(""))
            )).ifPresent(body -> {
                if (!Ui.confirm("Xác nhận kết thúc hiệu lực chính sách này?")) return;
                Ui.async(() -> session.api().patch("/api/v1/fin/fee-policies/" + sel.path("id").asLong() + "/end", body), r -> {
                    Ui.info("Đã kết thúc hiệu lực chính sách");
                    pane.reload();
                });
            });
        });

        pane.setToolbar(new HBox(8, feeTypeFilter, unitFilter, activeOnly, search, new Separator(), add, end));
        pane.setPadding(new Insets(12));
        reloadFeeTypeOptions.run();
        pane.search();
        return pane;
    }

    private void openCreatePolicyDialog(PagedPane pane) {
        Ui.async(() -> session.api().get("/api/v1/fin/fee-types", Map.of("includeInactive", false)), arr -> {
            List<Option> ftOpts = new ArrayList<>();
            for (JsonNode ft : Ui.list(arr)) {
                ftOpts.add(new Option(
                        ft.path("id").asLong(),
                        ft.path("code").asText() + " - " + ft.path("name").asText() + " (" + ft.path("category").asText() + ")"));
            }
            if (ftOpts.isEmpty()) {
                Ui.info("Chưa có loại khoản thu đang hoạt động để cấu hình chính sách.");
                return;
            }
            FormDialog.show("Chọn loại khoản thu", List.of(
                    Field.combo("feeTypeId", "Loại khoản thu", ftOpts).required().value(ftOpts.get(0).value())
            )).ifPresent(selected -> {
                long feeTypeId = ((Number) selected.get("feeTypeId")).longValue();
                boolean parking = Ui.list(arr).stream().anyMatch(ft ->
                        ft.path("id").asLong() == feeTypeId && "PARKING".equals(ft.path("category").asText()));
                List<Option> allowedMethods = METHODS.stream().filter(o ->
                        parking == "PER_VEHICLE".equals(o.value())).toList();
                List<Field> fields = new ArrayList<>();
                fields.add(Field.combo("calculationMethod", "Phương thức tính", allowedMethods).required()
                        .value(parking ? "PER_VEHICLE" : "PER_AREA"));
                if (parking) fields.add(Field.combo("vehicleTypeCode", "Loại phương tiện", List.of(
                        new Option("MOTORBIKE", "Xe máy (MOTORBIKE)"),
                        new Option("CAR", "Ô tô (CAR)"),
                        new Option(null, "Mọi loại xe — cùng đơn giá"))).required().value("MOTORBIKE"));
                fields.addAll(List.of(
                        Field.decimal("unitPrice", "Đơn giá (VNĐ)").required().value("0"),
                        Field.combo("billingCycle", "Chu kỳ", CYCLES).required().value("MONTHLY"),
                        Field.combo("unitType", "Loại Unit áp dụng", UNIT_TYPES),
                        Field.date("effectiveFrom", "Hiệu lực từ ngày").required(),
                        Field.date("effectiveTo", "Hiệu lực đến ngày (để trống nếu vô thời hạn)"),
                        Field.text("note", "Ghi chú")));
                FormDialog.show("Tạo chính sách tính phí mới", fields).ifPresent(body -> {
                    body.put("feeTypeId", feeTypeId);
                    if (!Ui.confirm("Xác nhận lưu chính sách mới?\nLưu ý: Chính sách chỉ áp dụng cho các nghĩa vụ thu phát sinh sau ngày hiệu lực, các khoản thu cũ giữ nguyên snapshot.")) {
                        return;
                    }
                    Ui.async(() -> session.api().post("/api/v1/fin/fee-policies", body), r -> {
                        String notice = r.path("notice").asText("");
                        Ui.info("Tạo chính sách tính phí thành công" + (notice.isBlank() ? "" : "\n" + notice));
                        pane.reload();
                    });
                });
            });
        });
    }

    // ========================================================= Loại khoản thu (UC-FIN-001)
    private Node feeTypesPane() {
        TableView<JsonNode> table = new TableView<>();
        table.getColumns().addAll(List.of(
                Ui.col("Mã", 90, Ui.text("code")),
                Ui.col("Tên khoản thu", 220, Ui.text("name")),
                Ui.col("Nhóm", 180, n -> labelOf(CATEGORIES, n.path("category").asText(""))),
                Ui.col("Tính chất", 110, n -> n.path("mandatory").asBoolean() ? "Bắt buộc" : "Tự nguyện"),
                Ui.col("Trạng thái", 100, n -> n.path("active").asBoolean() ? "Đang dùng" : "Ngừng dùng"),
                Ui.col("Mô tả", 260, Ui.text("description"))
        ));

        CheckBox includeInactive = new CheckBox("Hiện cả loại đã ngừng");
        Runnable reload = () -> Ui.async(
                () -> session.api().get("/api/v1/fin/fee-types", Map.of("includeInactive", includeInactive.isSelected())),
                arr -> table.getItems().setAll(Ui.list(arr)));
        includeInactive.setOnAction(e -> reload.run());

        Button refresh = new Button("Tải lại");
        refresh.setOnAction(e -> reload.run());

        boolean canWriteFeeType = session.isAccountant();
        Button add = new Button("Thêm loại khoản thu");
        add.setVisible(canWriteFeeType);
        add.setManaged(canWriteFeeType);
        add.setOnAction(e -> FormDialog.show("Thêm loại khoản thu", List.of(
                Field.text("code", "Mã khoản thu").required(),
                Field.text("name", "Tên khoản thu").required(),
                Field.combo("category", "Nhóm", CATEGORIES).required().value("SERVICE"),
                Field.combo("mandatory", "Tính chất", List.of(
                        new Option(true, "Bắt buộc"),
                        new Option(false, "Tự nguyện"))).required().value(true),
                Field.text("description", "Mô tả")
        )).ifPresent(body -> {
            if (!Ui.confirm("Xác nhận tạo loại khoản thu mới?")) return;
            Ui.async(() -> session.api().post("/api/v1/fin/fee-types", body), r -> {
                String notice = r.path("notice").asText("");
                Ui.info("Tạo loại khoản thu thành công" + (notice.isBlank() ? "" : "\n" + notice));
                reload.run();
            });
        }));

        Button edit = new Button("Sửa");
        edit.setVisible(canWriteFeeType);
        edit.setManaged(canWriteFeeType);
        edit.setOnAction(e -> {
            JsonNode sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) {
                Ui.info("Vui lòng chọn một loại khoản thu");
                return;
            }
            FormDialog.show("Sửa loại khoản thu " + sel.path("code").asText(), List.of(
                    Field.text("name", "Tên khoản thu").required().value(sel.path("name").asText()),
                    Field.text("description", "Mô tả").value(sel.path("description").asText(""))
            )).ifPresent(body -> Ui.async(
                    () -> session.api().put("/api/v1/fin/fee-types/" + sel.path("id").asLong(), body),
                    r -> {
                        Ui.info("Đã cập nhật loại khoản thu");
                        reload.run();
                    }));
        });

        Button deactivate = new Button("Ngừng sử dụng");
        deactivate.setVisible(canWriteFeeType);
        deactivate.setManaged(canWriteFeeType);
        deactivate.setOnAction(e -> {
            JsonNode sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) {
                Ui.info("Vui lòng chọn một loại khoản thu");
                return;
            }
            if (!Ui.confirm("Xác nhận ngừng sử dụng loại khoản thu " + sel.path("code").asText() + "?")) return;
            Ui.async(() -> session.api().patch("/api/v1/fin/fee-types/" + sel.path("id").asLong() + "/deactivate", null), r -> {
                Ui.info("Đã ngừng sử dụng loại khoản thu");
                reload.run();
            });
        });

        HBox bar = new HBox(8, includeInactive, refresh, new Separator(), add, edit, deactivate);
        bar.setPadding(new Insets(0, 0, 8, 0));

        BorderPane bp = new BorderPane(table);
        bp.setTop(bar);
        bp.setPadding(new Insets(12));
        reload.run();
        return bp;
    }

    private static String labelOf(List<Option> opts, String val) {
        for (Option o : opts) {
            if (Objects.equals(o.value(), val)) return o.label();
        }
        return val;
    }
}
