package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.FormDialog.Field;
import com.bluemoon.desktop.ui.FormDialog.Option;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;

import java.util.*;

/**
 * Màn hình Nghiệp vụ Thu phí & Công nợ (UC-FIN-003..007):
 * - Tab 1: Kỳ thu / Đợt đóng góp (tạo, mở, đóng kỳ; xem trước & sinh nghĩa vụ thu)
 * - Tab 2: Nghĩa vụ thu & Công nợ (tra cứu, ghi nhận thanh toán, hủy/sinh lại, xem lịch sử giao dịch)
 * - Tab 3: Lịch sử giao dịch thanh toán (tra cứu & hủy giao dịch VOIDED có lý do)
 * - Tab 4: Bảng kê & Thông báo thu phí (UC-FIN-008: xem trước, xuất PDF/Excel để in)
 * - Tab 5: Thống kê thu phí cơ bản (UC-REP-001: đã thu / chưa thu / còn thiếu, tổng quyên góp, xuất CSV)
 */
public class FinOperationsView extends TabPane {

    private static final List<Option> PERIOD_STATUSES = List.of(
            new Option(null, "Tất cả trạng thái"),
            new Option("DRAFT", "Nháp (DRAFT)"),
            new Option("OPEN", "Đang mở (OPEN)"),
            new Option("CLOSED", "Đã đóng (CLOSED)")
    );

    private static final List<Option> CHARGE_STATUSES = List.of(
            new Option(null, "Tất cả trạng thái"),
            new Option("UNPAID", "Chưa đóng (UNPAID)"),
            new Option("PARTIAL", "Còn thiếu (PARTIAL)"),
            new Option("PAID", "Đã đóng đủ (PAID)"),
            new Option("CANCELLED", "Đã hủy (CANCELLED)")
    );

    private static final List<Option> PAYMENT_METHODS = List.of(
            new Option("CASH", "Tiền mặt (CASH)"),
            new Option("BANK_TRANSFER", "Chuyển khoản (BANK_TRANSFER)")
    );

    private static final List<Option> PAYMENT_STATUSES = List.of(
            new Option(null, "Tất cả trạng thái"),
            new Option("POSTED", "Hiệu lực (POSTED)"),
            new Option("VOIDED", "Đã hủy (VOIDED)")
    );

    private final Session session;

    public FinOperationsView(Session session) {
        this.session = session;
        setTabClosingPolicy(TabClosingPolicy.UNAVAILABLE);
        getTabs().addAll(
                new Tab("Kỳ thu & Sinh nghĩa vụ", periodsPane()),
                new Tab("Công nợ & Thanh toán", chargesPane()),
                new Tab("Lịch sử giao dịch", paymentsPane()),
                new Tab("Bảng kê & Thông báo", statementPane()),
                new Tab("Thống kê thu phí", statisticsPane())
        );
    }

    // ========================================================= Tab 1: Kỳ thu (UC-FIN-003 & UC-FIN-004)
    private Node periodsPane() {
        ComboBox<Option> statusFilter = new ComboBox<>();
        statusFilter.getItems().addAll(PERIOD_STATUSES);
        statusFilter.getSelectionModel().selectFirst();

        TextField keyword = new TextField();
        keyword.setPromptText("Tìm mã / tên kỳ thu...");
        keyword.setPrefWidth(200);

        PagedPane pane = new PagedPane(List.of(
                Ui.col("ID", 50, Ui.text("id")),
                Ui.col("Mã kỳ", 120, Ui.text("code")),
                Ui.col("Tên kỳ thu", 200, Ui.text("name")),
                Ui.col("Khoản thu", 130, n -> n.path("feeTypeCode").asText("") + " - " + n.path("feeTypeName").asText("")),
                Ui.col("Bắt đầu", 95, Ui.date("startDate")),
                Ui.col("Kết thúc", 95, Ui.date("endDate")),
                Ui.col("Hạn nộp", 95, Ui.date("dueDate")),
                Ui.col("Trạng thái", 95, Ui.text("status"))
        ), page -> () -> {
            Map<String, Object> q = new LinkedHashMap<>();
            if (statusFilter.getValue() != null && statusFilter.getValue().value() != null) {
                q.put("status", statusFilter.getValue().value());
            }
            if (!keyword.getText().isBlank()) {
                q.put("keyword", keyword.getText().trim());
            }
            q.put("page", page);
            q.put("size", 20);
            return session.api().get("/api/v1/fin/collection-periods", q);
        });

        Button search = new Button("Tìm");
        search.setDefaultButton(true);
        search.setOnAction(e -> pane.search());

        Button create = new Button("Tạo kỳ thu");
        Button open = new Button("Mở kỳ (OPEN)");
        Button generate = new Button("Sinh nghĩa vụ thu");
        Button close = new Button("Đóng kỳ (CLOSED)");

        boolean isAcc = session.isAccountant();
        for (Button b : List.of(create, open, generate, close)) {
            b.setVisible(isAcc);
            b.setManaged(isAcc);
        }

        create.setOnAction(e -> openCreatePeriodDialog(pane));

        open.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            if (!Ui.confirm("Mở kỳ thu " + sel.path("code").asText() + " sang trạng thái OPEN?")) return;
            Ui.async(() -> session.api().post("/api/v1/fin/collection-periods/" + sel.path("id").asLong() + "/open", null), r -> {
                Ui.info("Đã mở kỳ thu thành công");
                pane.reload();
            });
        });

        generate.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            long periodId = sel.path("id").asLong();
            generate.setDisable(true);
            Ui.async(() -> session.api().get("/api/v1/fin/collection-periods/" + periodId + "/charges/preview", null), preview -> {
                String msg = String.format(
                        "Xem trước sinh nghĩa vụ cho kỳ %s:\n- Hộ đang cư trú: %d\n- Sẽ sinh mới: %d hộ\n- Bỏ qua (đã có): %d hộ\n- Tổng tiền phải thu: %s VNĐ\n\nXác nhận sinh nghĩa vụ thu?",
                        preview.path("collectionPeriodCode").asText(),
                        preview.path("totalActiveHouseholds").asInt(),
                        preview.path("toGenerateCount").asInt(),
                        preview.path("skippedExistingCount").asInt(),
                        preview.path("totalAmountDue").asText("0"));
                boolean parking = "PRK".equals(preview.path("feeTypeCode").asText())
                        || preview.path("skippedNoVehicleCount").asInt() > 0
                        || Ui.list(preview.path("items")).stream().anyMatch(n ->
                                "PER_VEHICLE".equals(n.path("calculationMethod").asText()));
                if (!(parking ? ParkingBillingDialogs.confirmGeneration(preview) : Ui.confirm(msg))) {
                    generate.setDisable(false);
                    return;
                }
                Ui.async(() -> session.api().post("/api/v1/fin/collection-periods/" + periodId + "/charges/generate", null), res -> {
                    Ui.info(String.format("Sinh nghĩa vụ thu thành công: %d hộ mới, %d đã có, %d không có xe, tổng phải thu %s VNĐ.",
                            res.path("generatedCount").asInt(),
                            res.path("skippedExistingCount").asInt(),
                            res.path("skippedNoVehicleCount").asInt(),
                            res.path("totalAmountDue").asText("0")));
                    generate.setDisable(false);
                    pane.reload();
                }, ex -> {
                    generate.setDisable(false);
                    Ui.error(ex.fullMessage());
                });
            }, ex -> {
                generate.setDisable(false);
                Ui.error(ex.fullMessage());
            });
        });

        close.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            if (!Ui.confirm("Đóng kỳ thu " + sel.path("code").asText() + " (CLOSED)? Sau khi đóng sẽ không thể sinh thêm nghĩa vụ hoặc hủy giao dịch thuộc kỳ này.")) {
                return;
            }
            Ui.async(() -> session.api().post("/api/v1/fin/collection-periods/" + sel.path("id").asLong() + "/close", null), r -> {
                Ui.info("Đã đóng kỳ thu thành công");
                pane.reload();
            });
        });

        pane.setToolbar(new HBox(8, statusFilter, keyword, search, new Separator(), create, open, generate, close));
        pane.setPadding(new Insets(12));
        pane.search();
        return pane;
    }

    private void openCreatePeriodDialog(PagedPane pane) {
        Ui.async(() -> session.api().get("/api/v1/fin/fee-types", Map.of("includeInactive", false)), arr -> {
            List<Option> ftOpts = new ArrayList<>();
            for (JsonNode ft : Ui.list(arr)) {
                ftOpts.add(new Option(ft.path("id").asLong(),
                        ft.path("code").asText() + " - " + ft.path("name").asText()));
            }
            if (ftOpts.isEmpty()) {
                Ui.info("Chưa có loại khoản thu đang hoạt động.");
                return;
            }
            FormDialog.show("Tạo kỳ thu / đợt đóng góp mới", List.of(
                    Field.combo("feeTypeId", "Loại khoản thu", ftOpts).required().value(ftOpts.get(0).value()),
                    Field.text("code", "Mã kỳ thu (vd: MGMT-2026-11)").required(),
                    Field.text("name", "Tên kỳ thu").required(),
                    Field.date("startDate", "Ngày bắt đầu").required(),
                    Field.date("endDate", "Ngày kết thúc").required(),
                    Field.date("dueDate", "Hạn nộp").required(),
                    Field.checkbox("openImmediately", "Mở kỳ ngay (OPEN)").value(true),
                    Field.text("description", "Mô tả")
            )).ifPresent(body -> Ui.async(() -> session.api().post("/api/v1/fin/collection-periods", body), r -> {
                Ui.info("Tạo kỳ thu thành công");
                pane.reload();
            }));
        });
    }

    // ========================================================= Tab 2: Nghĩa vụ thu & Công nợ (UC-FIN-004, 005, 007)
    private Node chargesPane() {
        ComboBox<Option> statusFilter = new ComboBox<>();
        statusFilter.getItems().addAll(CHARGE_STATUSES);
        statusFilter.getSelectionModel().selectFirst();

        TextField keyword = new TextField();
        keyword.setPromptText("Căn hộ / Mã hộ / Mã kỳ...");
        keyword.setPrefWidth(210);

        PagedPane pane = new PagedPane(List.of(
                Ui.col("ID", 50, Ui.text("id")),
                Ui.col("Kỳ thu", 115, Ui.text("collectionPeriodCode")),
                Ui.col("Khoản thu", 120, Ui.text("feeTypeName")),
                Ui.col("Căn hộ", 75, Ui.text("unitCode")),
                Ui.col("Mã hộ", 110, Ui.text("householdCode")),
                Ui.col("Phải thu", 105, Ui.text("amountDue")),
                Ui.col("Đã thu", 105, Ui.text("amountPaid")),
                Ui.col("Còn nợ", 105, Ui.text("remainingAmount")),
                Ui.col("Vượt", 85, Ui.text("overpaidAmount")),
                Ui.col("Trạng thái", 95, Ui.text("status"))
        ), page -> () -> {
            Map<String, Object> q = new LinkedHashMap<>();
            if (statusFilter.getValue() != null && statusFilter.getValue().value() != null) {
                q.put("status", statusFilter.getValue().value());
            }
            if (!keyword.getText().isBlank()) {
                q.put("keyword", keyword.getText().trim());
            }
            q.put("page", page);
            q.put("size", 20);
            return session.api().get("/api/v1/fin/charges", q);
        });

        Button search = new Button("Tìm");
        search.setDefaultButton(true);
        search.setOnAction(e -> pane.search());

        Button pay = new Button("Ghi nhận thanh toán");
        Button cancel = new Button("Hủy nghĩa vụ");
        Button history = new Button("Lịch sử thu");
        Button parkingDetails = new Button("Chi tiết xe");
        parkingDetails.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            long id = sel.path("id").asLong();
            Ui.async(() -> session.api().get("/api/v1/fin/charges/" + id, null),
                    ParkingBillingDialogs::details);
        });

        boolean isAcc = session.isAccountant();
        pay.setVisible(isAcc);
        pay.setManaged(isAcc);
        cancel.setVisible(isAcc);
        cancel.setManaged(isAcc);

        pay.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            long chargeId = sel.path("id").asLong();
            String remaining = sel.path("remainingAmount").asText("0");
            FormDialog.show("Ghi nhận thanh toán – " + sel.path("unitCode").asText() + " / " + sel.path("collectionPeriodCode").asText(), List.of(
                    Field.decimal("amountReceived", "Số tiền thực nhận (VNĐ)").required().value(remaining),
                    Field.combo("paymentMethod", "Phương thức", PAYMENT_METHODS).required().value("CASH"),
                    Field.text("referenceNo", "Số tham chiếu ngân hàng (bắt buộc nếu CK)"),
                    Field.text("payerName", "Người nộp tiền"),
                    Field.text("note", "Ghi chú"),
                    Field.checkbox("confirmOverpayment", "Xác nhận thanh toán vượt (nếu đã PAID)").value(false)
            )).ifPresent(body -> {
                body.put("householdChargeId", chargeId);
                Ui.async(() -> session.api().post("/api/v1/fin/payments", body), res -> {
                    String notice = res.path("notice").asText("");
                    Ui.info("Ghi nhận thanh toán thành công!\nPhiếu thu: " + res.path("receiptCode").asText()
                            + "\nTrạng thái mới: " + res.path("chargeStatus").asText()
                            + (notice.isBlank() ? "" : "\n" + notice));
                    pane.reload();
                });
            });
        });

        cancel.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            FormDialog.show("Hủy nghĩa vụ thu #" + sel.path("id").asText(), List.of(
                    Field.text("reason", "Lý do hủy")
            )).ifPresent(body -> {
                String reason = Objects.toString(body.get("reason"), "");
                String path = "/api/v1/fin/charges/" + sel.path("id").asLong() + "/cancel"
                        + (reason.isBlank() ? "" : "?reason=" + java.net.URLEncoder.encode(reason, java.nio.charset.StandardCharsets.UTF_8));
                Ui.async(() -> session.api().post(path, null), r -> {
                    Ui.info("Đã hủy nghĩa vụ thu");
                    pane.reload();
                });
            });
        });

        history.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            long chargeId = sel.path("id").asLong();
            Ui.async(() -> session.api().get("/api/v1/fin/debts/charges/" + chargeId + "/history", null), detail -> {
                StringBuilder sb = new StringBuilder();
                sb.append("Căn hộ: ").append(sel.path("unitCode").asText())
                        .append(" | Hộ: ").append(sel.path("householdCode").asText())
                        .append("\nPhải thu: ").append(sel.path("amountDue").asText())
                        .append(" | Đã thu: ").append(sel.path("amountPaid").asText())
                        .append(" | Còn nợ: ").append(sel.path("remainingAmount").asText())
                        .append("\n\nDanh sách giao dịch:\n");
                List<JsonNode> txs = Ui.list(detail.path("transactions"));
                if (txs.isEmpty()) {
                    sb.append("(Chưa có giao dịch nào)");
                } else {
                    for (JsonNode tx : txs) {
                        sb.append(String.format("- %s | %s | Nhận: %s (Áp dụng: %s, Vượt: %s) | %s%s\n",
                                tx.path("receiptCode").asText(),
                                tx.path("paymentMethod").asText(),
                                tx.path("amountReceived").asText(),
                                tx.path("amountApplied").asText(),
                                tx.path("overpaidAmount").asText(),
                                tx.path("status").asText(),
                                "VOIDED".equals(tx.path("status").asText()) ? " (Lý do: " + tx.path("voidReason").asText() + ")" : ""));
                    }
                }
                Ui.info(sb.toString());
            });
        });

        pane.setToolbar(new HBox(8, statusFilter, keyword, search, new Separator(), pay, cancel, history, parkingDetails));
        pane.setPadding(new Insets(12));
        pane.search();
        return pane;
    }

    // ========================================================= Tab 3: Lịch sử giao dịch & Hủy VOIDED (UC-FIN-006)
    private Node paymentsPane() {
        ComboBox<Option> statusFilter = new ComboBox<>();
        statusFilter.getItems().addAll(PAYMENT_STATUSES);
        statusFilter.getSelectionModel().selectFirst();

        TextField keyword = new TextField();
        keyword.setPromptText("Số phiếu thu / Người nộp / Số tham chiếu...");
        keyword.setPrefWidth(240);

        PagedPane pane = new PagedPane(List.of(
                Ui.col("ID", 50, Ui.text("id")),
                Ui.col("Phiếu thu", 130, Ui.text("receiptCode")),
                Ui.col("Charge ID", 80, Ui.text("householdChargeId")),
                Ui.col("Thực nhận", 105, Ui.text("amountReceived")),
                Ui.col("Áp dụng", 105, Ui.text("amountApplied")),
                Ui.col("Vượt", 85, Ui.text("overpaidAmount")),
                Ui.col("Phương thức", 115, Ui.text("paymentMethod")),
                Ui.col("Số tham chiếu", 130, Ui.text("referenceNo")),
                Ui.col("Trạng thái", 90, Ui.text("status")),
                Ui.col("Lý do hủy", 160, Ui.text("voidReason"))
        ), page -> () -> {
            Map<String, Object> q = new LinkedHashMap<>();
            if (statusFilter.getValue() != null && statusFilter.getValue().value() != null) {
                q.put("status", statusFilter.getValue().value());
            }
            if (!keyword.getText().isBlank()) {
                q.put("keyword", keyword.getText().trim());
            }
            q.put("page", page);
            q.put("size", 20);
            return session.api().get("/api/v1/fin/payments", q);
        });

        Button search = new Button("Tìm");
        search.setDefaultButton(true);
        search.setOnAction(e -> pane.search());

        Button voidBtn = new Button("Hủy giao dịch (VOIDED)");
        voidBtn.setVisible(session.isAccountant());
        voidBtn.setManaged(session.isAccountant());
        voidBtn.setOnAction(e -> {
            JsonNode sel = pane.requireSelection();
            if (sel == null) return;
            FormDialog.show("Hủy giao dịch " + sel.path("receiptCode").asText(), List.of(
                    Field.text("reason", "Lý do hủy (bắt buộc)").required()
            )).ifPresent(body -> {
                if (!Ui.confirm("Xác nhận hủy giao dịch " + sel.path("receiptCode").asText() + " sang VOIDED?\nGiao dịch sẽ không bị xóa vật lý và công nợ sẽ được tính lại.")) {
                    return;
                }
                Ui.async(() -> session.api().post("/api/v1/fin/payments/" + sel.path("id").asLong() + "/void", body), res -> {
                    Ui.info("Đã hủy giao dịch thành công (VOIDED). Trạng thái công nợ mới: " + res.path("chargeStatus").asText());
                    pane.reload();
                });
            });
        });

        pane.setToolbar(new HBox(8, statusFilter, keyword, search, new Separator(), voidBtn));
        pane.setPadding(new Insets(12));
        pane.search();
        return pane;
    }

    // ========================================================= Tab 4: Bảng kê / thông báo thu phí (UC-FIN-008)
    private Node statementPane() {
        ComboBox<Option> periodBox = new ComboBox<>();
        periodBox.setPromptText("Chọn kỳ thu...");
        periodBox.setPrefWidth(300);

        ComboBox<Option> formatBox = new ComboBox<>();
        formatBox.getItems().addAll(new Option("PDF", "PDF"), new Option("EXCEL", "Excel (.xlsx)"));
        formatBox.getSelectionModel().selectFirst();

        ComboBox<Option> modeBox = new ComboBox<>();
        modeBox.getItems().addAll(new Option("NOTICE", "Thông báo từng hộ"), new Option("SUMMARY", "Bảng kê tổng hợp toàn kỳ"));
        modeBox.getSelectionModel().selectFirst();

        TableView<JsonNode> table = new TableView<>();
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.getColumns().addAll(List.of(
                Ui.col("Căn hộ", 90, Ui.text("unitCode")),
                Ui.col("Mã hộ", 130, Ui.text("householdCode")),
                Ui.col("Công thức", 230, n -> n.path("lines").path(0).path("formula").asText("")),
                Ui.col("Phải thu", 110, Ui.text("totalDue")),
                Ui.col("Đã thu", 110, Ui.text("totalPaid")),
                Ui.col("Còn nợ", 110, Ui.text("totalRemaining"))
        ));
        table.setPlaceholder(new Label("Chọn kỳ thu rồi bấm \"Xem trước\""));

        Label summary = new Label();
        Label skipped = new Label();
        skipped.setWrapText(true);

        Button reloadPeriods = new Button("Tải kỳ thu");
        Runnable loadPeriods = () -> {
            reloadPeriods.setDisable(true);
            Ui.async(() -> {
                List<Option> options = new ArrayList<>();
                for (int i = 0; ; i++) {
                    JsonNode page = session.api().get("/api/v1/fin/collection-periods", Map.of("page", i, "size", 100));
                    for (JsonNode p : Ui.list(page.path("content"))) {
                        options.add(new Option(p.path("id").asLong(), p.path("code").asText() + " - " + p.path("name").asText()));
                    }
                    if (i + 1 >= page.path("totalPages").asInt()) break;
                }
                return options;
            }, options -> {
                Object prior = periodBox.getValue() == null ? null : periodBox.getValue().value();
                periodBox.getItems().setAll(options);
                periodBox.setValue(options.stream().filter(o -> Objects.equals(o.value(), prior)).findFirst().orElse(null));
                reloadPeriods.setDisable(false);
            }, ex -> {
                reloadPeriods.setDisable(false);
                Ui.error(ex.fullMessage());
            });
        };
        reloadPeriods.setOnAction(e -> loadPeriods.run());
        loadPeriods.run();

        Button preview = new Button("Xem trước");
        Button export = new Button("Xuất file để in");
        Button detail = new Button("Chi tiết khoản thu / xe");
        export.setDisable(true);
        detail.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        detail.setOnAction(e -> {
            JsonNode selected = table.getSelectionModel().getSelectedItem();
            if (selected != null) ParkingBillingDialogs.statement(selected);
        });
        final long[] previewSequence = {0};
        periodBox.valueProperty().addListener((obs, old, current) -> {
            previewSequence[0]++;
            table.getItems().clear();
            summary.setText("");
            skipped.setText("");
            export.setDisable(true);
        });
        preview.setOnAction(e -> {
            if (periodBox.getValue() == null) {
                Ui.error("Vui lòng chọn kỳ thu");
                return;
            }
            Map<String, Object> q = Map.of("collectionPeriodId", periodBox.getValue().value());
            long sequence = ++previewSequence[0];
            table.getItems().clear();
            summary.setText("");
            skipped.setText("");
            export.setDisable(true);
            Ui.async(() -> session.api().get("/api/v1/fin/statements/preview", q), st -> {
                if (sequence != previewSequence[0]) return;
                table.getItems().setAll(Ui.list(st.path("statements")));
                summary.setText(String.format("%d hộ | Phải thu: %s | Đã thu: %s | Còn nợ: %s VNĐ | Hạn nộp: %s",
                        st.path("householdCount").asInt(), st.path("totalAmountDue").asText("0"),
                        st.path("totalAmountPaid").asText("0"), st.path("totalRemaining").asText("0"),
                        Ui.dmy(st.path("dueDate").asText(""))));
                List<String> missing = Ui.list(st.path("skippedHouseholds")).stream().map(JsonNode::asText).toList();
                skipped.setText(missing.isEmpty() ? "" : "Hộ không có nghĩa vụ: " + String.join(", ", missing));
                export.setDisable(false);
            }, ex -> {
                if (sequence == previewSequence[0]) Ui.error(ex.fullMessage());
            });
        });


        export.setOnAction(e -> {
            if (periodBox.getValue() == null) {
                Ui.error("Vui lòng chọn kỳ thu");
                return;
            }
            String format = (String) formatBox.getValue().value();
            String mode = (String) modeBox.getValue().value();
            String ext = "PDF".equals(format) ? ".pdf" : ".xlsx";
            FileChooser fc = new FileChooser();
            fc.setTitle("Lưu bảng kê / thông báo thu phí");
            fc.setInitialFileName(("NOTICE".equals(mode) ? "thong-bao-thu-phi" : "bang-ke-thu-phi") + ext);
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                    "PDF".equals(format) ? "PDF (*.pdf)" : "Excel (*.xlsx)", "*" + ext));
            File file = fc.showSaveDialog(getScene().getWindow());
            if (file == null) return;

            Map<String, Object> q = new LinkedHashMap<>();
            q.put("collectionPeriodId", periodBox.getValue().value());
            q.put("format", format);
            q.put("mode", mode);
            List<JsonNode> picked = table.getSelectionModel().getSelectedItems();
            if (!picked.isEmpty()) { // không chọn dòng nào = toàn bộ hộ trong kỳ
                StringJoiner ids = new StringJoiner(",");
                for (JsonNode n : picked) ids.add(n.path("householdId").asText());
                q.put("householdIds", ids.toString());
            }
            Ui.async(() -> session.api().download("/api/v1/fin/statements/export", q), bytes -> {
                try {
                    Files.write(file.toPath(), bytes);
                    Ui.info("Đã xuất tệp: " + file.getAbsolutePath());
                } catch (Exception ex) {
                    Ui.error("Không ghi được tệp: " + ex.getMessage());
                }
            });
        });

        javafx.scene.layout.FlowPane toolbar = new javafx.scene.layout.FlowPane(8, 8, periodBox, reloadPeriods, preview, detail, modeBox, formatBox, export);
        Label hint = new Label("Chọn các dòng (Ctrl/Shift + click) để chỉ xuất một số hộ; không chọn dòng nào sẽ xuất toàn bộ hộ trong kỳ.");
        VBox box = new VBox(8, toolbar, hint, table, summary, skipped);
        VBox.setVgrow(table, javafx.scene.layout.Priority.ALWAYS);
        box.setPadding(new Insets(12));
        return box;
    }

    // ========================================================= Tab 5: Thống kê thu phí cơ bản (UC-REP-001)
    private Node statisticsPane() {
        ComboBox<Option> periodBox = new ComboBox<>();
        periodBox.getItems().add(new Option(null, "Tất cả kỳ thu"));
        periodBox.getSelectionModel().selectFirst();
        periodBox.setPrefWidth(280);

        ComboBox<Option> statusBox = new ComboBox<>();
        statusBox.getItems().addAll(new Option(null, "Mọi trạng thái"), new Option("PAID", "Đã đóng"),
                new Option("PARTIAL", "Còn thiếu"), new Option("UNPAID", "Chưa đóng"));
        statusBox.getSelectionModel().selectFirst();

        Ui.async(() -> session.api().get("/api/v1/fin/collection-periods", Map.of("page", 0, "size", 100)), page -> {
            for (JsonNode p : Ui.list(page.path("content"))) {
                periodBox.getItems().add(new Option(p.path("id").asLong(),
                        p.path("code").asText() + " - " + p.path("name").asText()));
            }
        });

        Label totals = new Label("Chọn kỳ thu rồi bấm \"Thống kê\"");
        Label households = new Label();
        Label donation = new Label();

        TableView<JsonNode> table = new TableView<>();
        table.getColumns().addAll(List.of(
                Ui.col("Kỳ thu", 100, Ui.text("collectionPeriodCode")),
                Ui.col("Khoản thu", 160, Ui.text("feeTypeName")),
                Ui.col("Căn hộ", 80, Ui.text("unitCode")),
                Ui.col("Mã hộ", 120, Ui.text("householdCode")),
                Ui.col("Phải thu", 100, Ui.text("amountDue")),
                Ui.col("Đã thu", 100, Ui.text("amountPaid")),
                Ui.col("Còn nợ", 100, Ui.text("remainingDebt")),
                Ui.col("Vượt", 80, Ui.text("overpaidAmount")),
                Ui.col("Trạng thái", 90, Ui.text("status"))
        ));

        java.util.function.Supplier<Map<String, Object>> query = () -> {
            Map<String, Object> q = new LinkedHashMap<>();
            if (periodBox.getValue() != null && periodBox.getValue().value() != null) {
                q.put("collectionPeriodId", periodBox.getValue().value());
            }
            if (statusBox.getValue() != null && statusBox.getValue().value() != null) {
                q.put("status", statusBox.getValue().value());
            }
            return q;
        };

        Button run = new Button("Thống kê");
        run.setDefaultButton(true);
        run.setOnAction(e -> {
            Map<String, Object> q = query.get();
            Ui.async(() -> session.api().get("/api/v1/rep/fee-statistics", q), st -> {
                totals.setText(String.format("Tổng phải thu: %s | Đã thu: %s | Còn nợ: %s VNĐ | Tỷ lệ thu: %s%%",
                        st.path("totalAmountDue").asText("0"), st.path("totalAmountPaid").asText("0"),
                        st.path("totalRemainingDebt").asText("0"), st.path("collectionRatePercent").asText("0")));
                households.setText(String.format("Số hộ: %d | Đã đóng: %d | Còn thiếu: %d | Chưa đóng: %d",
                        st.path("totalHouseholds").asInt(), st.path("paidHouseholds").asInt(),
                        st.path("partialHouseholds").asInt(), st.path("unpaidHouseholds").asInt()));
                donation.setText("Tổng quyên góp tự nguyện đã thu: " + st.path("donationTotalCollected").asText("0") + " VNĐ"
                        + (st.path("notice").isNull() || st.path("notice").asText("").isBlank()
                        ? "" : "  (" + st.path("notice").asText() + ")"));
                table.getItems().setAll(Ui.list(st.path("households")));
            });
        });

        Button export = new Button("Xuất CSV");
        export.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Lưu thống kê thu phí");
            fc.setInitialFileName("thong-ke-thu-phi.csv");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV (*.csv)", "*.csv"));
            File file = fc.showSaveDialog(getScene().getWindow());
            if (file == null) return;
            Map<String, Object> q = query.get();
            Ui.async(() -> session.api().download("/api/v1/rep/fee-statistics/export", q), bytes -> {
                try {
                    Files.write(file.toPath(), bytes);
                    Ui.info("Đã xuất tệp: " + file.getAbsolutePath());
                } catch (Exception ex) {
                    Ui.error("Không ghi được tệp: " + ex.getMessage());
                }
            });
        });

        VBox box = new VBox(8, new HBox(8, periodBox, statusBox, run, export), totals, households, donation, table);
        VBox.setVgrow(table, javafx.scene.layout.Priority.ALWAYS);
        box.setPadding(new Insets(12));
        return box;
    }
}
