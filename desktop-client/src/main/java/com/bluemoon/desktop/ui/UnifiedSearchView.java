package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Màn hình Tra cứu tổng hợp nhiều phân hệ – UC-REP-002 (WBS 3.5.1).
 * Hiển thị cho cả 3 vai trò ADMIN, RESIDENT_MANAGER, ACCOUNTANT; tự ẩn khối dữ liệu ngoài phạm vi quyền.
 */
public class UnifiedSearchView extends BorderPane {

    private final Session session;
    private final Consumer<String> navigateToTab;
    private final VBox resultContainer = new VBox(12);
    private long searchSequence;

    public UnifiedSearchView(Session session, Consumer<String> navigateToTab) {
        this.session = session;
        this.navigateToTab = navigateToTab;

        TextField queryInput = new TextField();
        queryInput.setPromptText("Nhập mã căn hộ (vd: A1205) hoặc số CCCD/CMND (9 hoặc 12 chữ số)");
        queryInput.setPrefWidth(420);

        Button searchBtn = new Button("Tra cứu tổng hợp");
        searchBtn.setDefaultButton(true);
        searchBtn.setOnAction(e -> doSearch(queryInput.getText()));

        Label hint = new Label("Phạm vi hiển thị tự động lọc theo vai trò: " + Ui.roleLabel(session.role()));
        hint.setStyle("-fx-text-fill: #64748b;");

        HBox toolbar = new HBox(10, queryInput, searchBtn, new Separator(), hint);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(12));

        resultContainer.setPadding(new Insets(0, 12, 12, 12));
        Label initial = new Label("Nhập mã căn hộ hoặc số CCCD/CMND rồi bấm \"Tra cứu tổng hợp\" để xem thông tin liên phân hệ.");
        initial.setStyle("-fx-text-fill: #64748b;");
        resultContainer.getChildren().add(initial);

        ScrollPane scroll = new ScrollPane(resultContainer);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent;");

        setTop(toolbar);
        setCenter(scroll);
    }

    private void doSearch(String raw) {
        String q = raw == null ? "" : raw.trim();
        if (q.isEmpty()) {
            Ui.error("Vui lòng nhập mã căn hộ hoặc số CCCD/CMND cần tra cứu");
            return;
        }
        long request = ++searchSequence;
        resultContainer.getChildren().setAll(new Label("Đang tra cứu…"));
        Ui.async(() -> session.api().get("/api/v1/rep/unified-search", Map.of("query", q)), data -> {
            if (request == searchSequence) renderResult(data);
        }, error -> {
            if (request == searchSequence) {
                resultContainer.getChildren().setAll(new Label("Không tải được kết quả. Vui lòng tra cứu lại."));
                Ui.error(error.fullMessage());
            }
        });
    }

    private void renderResult(JsonNode data) {
        resultContainer.getChildren().clear();

        if (!data.path("found").asBoolean(false)) {
            Label empty = new Label("Không có dữ liệu phù hợp với điều kiện tra cứu: " + data.path("query").asText(""));
            empty.setStyle("-fx-font-weight: bold; -fx-text-fill: #b45309;");
            empty.setPadding(new Insets(8, 0, 0, 0));
            resultContainer.getChildren().add(empty);
            return;
        }

        // Cảnh báo từng phần nếu có phân hệ phụ trợ chưa kết nối / không phản hồi (UC-REP-002 4.1)
        JsonNode warnings = data.path("warnings");
        if (warnings.isArray() && !warnings.isEmpty()) {
            StringBuilder wb = new StringBuilder();
            for (JsonNode w : warnings) {
                if (!wb.isEmpty()) wb.append("\n");
                wb.append("• ").append(w.asText());
            }
            Label warnBox = new Label(wb.toString());
            warnBox.setWrapText(true);
            warnBox.setPadding(new Insets(8, 10, 8, 10));
            warnBox.setStyle("-fx-background-color: #fffbeb; -fx-border-color: #fde68a; -fx-border-radius: 4; -fx-text-fill: #92400e;");
            warnBox.setMaxWidth(Double.MAX_VALUE);
            resultContainer.getChildren().add(warnBox);
        }

        List<String> sections = Ui.list(data.path("includedSections")).stream().map(JsonNode::asText).toList();

        if (sections.contains("RESIDENCY") && !data.path("residency").isMissingNode()) {
            resultContainer.getChildren().add(buildResidencyBox(data.path("residency")));
        }
        if (sections.contains("FINANCE") && !data.path("finance").isMissingNode()) {
            resultContainer.getChildren().add(buildFinanceBox(data.path("finance")));
        }
        if (sections.contains("PARKING") && !data.path("parking").isMissingNode()) {
            resultContainer.getChildren().add(buildParkingBox(data.path("parking")));
        }
    }

    private TitledPane buildResidencyBox(JsonNode r) {
        String unitSummary = r.path("unitCode").asText("(Chưa gắn căn hộ)")
                + "  |  Loại: " + r.path("unitType").asText("-")
                + "  |  Tầng: " + r.path("floorNumber").asText("-")
                + "  |  Diện tích: " + r.path("areaM2").asText("-") + " m²"
                + "  |  Trạng thái: " + r.path("occupancyStatus").asText("-");

        String hhSummary = "Hộ gia đình: " + r.path("householdCode").asText("(Trống)")
                + "  |  Chủ hộ: " + r.path("headFullName").asText("(Chưa có)")
                + "  |  Nhân khẩu đang ở: " + r.path("activeMemberCount").asInt(0);

        VBox content = new VBox(8);
        Label l1 = new Label(unitSummary);
        l1.setStyle("-fx-font-weight: bold;");
        Label l2 = new Label(hhSummary);

        Button openHom = new Button("Mở màn hình Cư dân & căn hộ");
        openHom.setOnAction(e -> navigateToTab.accept("Cư dân & căn hộ"));

        HBox headBar = new HBox(12, new VBox(4, l1, l2), openHom);
        HBox.setHgrow(headBar.getChildren().get(0), Priority.ALWAYS);
        headBar.setAlignment(Pos.CENTER_LEFT);
        content.getChildren().add(headBar);

        JsonNode matched = r.path("matchedResident");
        if (!matched.isMissingNode() && !matched.isNull()) {
            Label mLabel = new Label("Nhân khẩu khớp CCCD: " + matched.path("fullName").asText()
                    + " (" + matched.path("nationalId").asText("") + ") — Trạng thái: " + matched.path("lifecycleStatus").asText());
            mLabel.setStyle("-fx-text-fill: #1d4ed8;");
            content.getChildren().add(mLabel);
        }

        TableView<JsonNode> memberTable = new TableView<>();
        memberTable.getColumns().addAll(List.of(
                Ui.col("Họ tên", 180, Ui.text("fullName")),
                Ui.col("Quan hệ với chủ hộ", 130, Ui.text("relationshipToHead")),
                Ui.col("CCCD/CMND", 130, Ui.text("nationalId")),
                Ui.col("Loại cư trú", 160, Ui.text("residenceType")),
                Ui.col("Trạng thái", 110, Ui.text("lifecycleStatus")),
                Ui.col("Chủ hộ", 70, n -> n.path("head").asBoolean() ? "Có" : "")
        ));
        memberTable.getItems().setAll(Ui.list(r.path("members")));
        memberTable.setPrefHeight(170);
        content.getChildren().add(memberTable);

        TitledPane tp = new TitledPane("1. Thông tin Cư trú (HOM)", content);
        tp.setCollapsible(false);
        return tp;
    }

    private TitledPane buildFinanceBox(JsonNode f) {
        VBox content = new VBox(8);
        String totals = String.format("Tổng phải thu: %s đ   |   Đã thu: %s đ   |   Còn nợ: %s đ",
                VndDisplay.format(f.path("totalAmountDue")),
                VndDisplay.format(f.path("totalAmountPaid")),
                VndDisplay.format(f.path("totalOutstandingDebt")));
        Label l = new Label(totals);
        l.setStyle("-fx-font-weight: bold;");

        Button openFin = new Button("Mở màn hình Chính sách phí");
        openFin.setOnAction(e -> navigateToTab.accept("Chính sách phí"));
        HBox bar = new HBox(12, l, openFin);
        bar.setAlignment(Pos.CENTER_LEFT);
        content.getChildren().add(bar);

        TableView<JsonNode> debtTable = new TableView<>();
        debtTable.getColumns().addAll(List.of(
                Ui.col("Kỳ thu", 110, Ui.text("periodCode")),
                Ui.col("Mã khoản thu", 110, Ui.text("feeTypeCode")),
                Ui.col("Tên khoản thu", 200, Ui.text("feeTypeName")),
                Ui.col("Phải thu (đ)", 120, n -> VndDisplay.format(n.path("amountDue"))),
                Ui.col("Đã thu (đ)", 120, n -> VndDisplay.format(n.path("amountPaid"))),
                Ui.col("Còn nợ (đ)", 120, n -> VndDisplay.format(n.path("outstandingDebt"))),
                Ui.col("Trạng thái", 110, Ui.text("status"))
        ));
        debtTable.getItems().setAll(Ui.list(f.path("items")));
        debtTable.setPrefHeight(140);
        debtTable.setPlaceholder(new Label(f.path("dataAvailable").asBoolean(true)
                ? "Hộ không có khoản công nợ tồn đọng"
                : f.path("warning").asText("Chưa có dữ liệu công nợ")));
        content.getChildren().add(debtTable);

        TitledPane tp = new TitledPane("2. Tình hình Công nợ (FIN)", content);
        tp.setCollapsible(false);
        return tp;
    }

    private TitledPane buildParkingBox(JsonNode p) {
        VBox content = new VBox(8);
        boolean available = p.path("dataAvailable").asBoolean(false);
        Label l = new Label(available
                ? "Số phương tiện đang hoạt động: " + p.path("activeVehicleCount").asInt(0)
                : "Không thể tải dữ liệu phương tiện");
        l.setStyle("-fx-font-weight: bold;");
        HBox bar = new HBox(12, l);
        bar.setAlignment(Pos.CENTER_LEFT);
        // Only RESIDENT_MANAGER has the PRK management tab (Phase 8).
        if (session.canWriteHom()) {
            Button openPrk = new Button("Mở màn hình Quản lý gửi xe");
            openPrk.setOnAction(e -> navigateToTab.accept("Quản lý gửi xe"));
            bar.getChildren().add(openPrk);
        }
        content.getChildren().add(bar);

        TableView<JsonNode> vehicleTable = new TableView<>();
        vehicleTable.getColumns().addAll(List.of(
                Ui.col("ID xe", 65, Ui.text("vehicleId")),
                Ui.col("Biển kiểm soát", 130, Ui.text("plateNumber")),
                Ui.col("Loại xe", 120, Ui.text("vehicleType")),
                Ui.col("Nhãn hiệu", 140, Ui.text("brand")),
                Ui.col("Màu sơn", 100, Ui.text("color")),
                Ui.col("Đăng ký", 120, Ui.text("registrationStatus")),
                Ui.col("Mã thẻ xe", 185, n -> n.path("cardNumber").asText("Chưa có thẻ hiệu lực"))
        ));
        if (available) vehicleTable.getItems().setAll(Ui.list(p.path("vehicles")));
        vehicleTable.setPrefHeight(140);
        vehicleTable.setPlaceholder(new Label(available
                ? "Căn hộ không có phương tiện đang hoạt động"
                : p.path("warning").asText("Chưa có dữ liệu phương tiện")));
        content.getChildren().add(vehicleTable);

        TitledPane tp = new TitledPane("3. Phương tiện Đăng ký (PRK)", content);
        tp.setCollapsible(false);
        return tp;
    }
}
