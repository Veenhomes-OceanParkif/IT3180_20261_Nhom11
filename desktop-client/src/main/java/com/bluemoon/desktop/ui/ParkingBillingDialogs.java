package com.bluemoon.desktop.ui;

import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.control.*;
import javafx.geometry.Insets;
import javafx.stage.Screen;
import javafx.scene.layout.*;
import java.util.List;

/** Read-only FIN snapshot presentation. Never recompute fee values or query live PRK data. */
final class ParkingBillingDialogs {
    private ParkingBillingDialogs() {}

    static String vehicleCount(JsonNode row) {
        return String.valueOf(row.path("parkingItems").size());
    }

    static void details(JsonNode charge) {
        boolean legacy = charge.path("parkingDetailsUnavailable").asBoolean()
                || ("PER_VEHICLE".equals(charge.path("calculationMethod").asText()) && charge.path("parkingItems").isEmpty());
        String note = legacy ? "Khoản thu cũ không có chi tiết phương tiện đã chốt."
                : charge.path("parkingItems").isEmpty() ? "Không có chi tiết phương tiện." : "Chi tiết theo snapshot đã lưu; không cộng thêm vào tổng nghĩa vụ thu.";
        show("Chi tiết phí gửi xe",note,charge.path("parkingItems"));
    }

    static void statement(JsonNode household) {
        TableView<JsonNode> lines = new TableView<>();
        lines.getColumns().addAll(List.of(Ui.col("Khoản thu",170,Ui.text("feeTypeName")),
                Ui.col("Công thức",300,Ui.text("formula")),Ui.col("Phải thu",120,n -> VndDisplay.format(n.path("amountDue")))));
        lines.getItems().setAll(Ui.list(household.path("lines")));
        lines.setPrefHeight(160);
        TableView<JsonNode> vehicles = vehicleTable();
        Label note = new Label();
        lines.getSelectionModel().selectedItemProperty().addListener((o,old,row) -> {
            vehicles.getItems().setAll(row==null?List.of():Ui.list(row.path("parkingItems")));
            note.setText(row==null?"Chọn khoản thu":row.path("parkingDetailsUnavailable").asBoolean()
                    ?"Khoản thu cũ không có chi tiết phương tiện đã chốt."
                    : "Chi tiết phương tiện theo snapshot của khoản thu.");
        });
        lines.getSelectionModel().selectFirst();
        VBox content = new VBox(8,lines,note,vehicles);
        VBox.setVgrow(vehicles,Priority.ALWAYS);
        dialog("Bảng kê — "+household.path("unitCode").asText(),content,ButtonType.CLOSE).showAndWait();
    }

    /** Show each household before asking for generation confirmation. */
    static boolean confirmGeneration(JsonNode preview) {
        Label period = wrapped("Kỳ thu: " + preview.path("collectionPeriodCode").asText());
        period.setStyle("-fx-font-weight: bold;");
        Label metrics = wrapped(String.format(
                "Hộ ACTIVE: %d  |  Sinh mới: %d  |  Đã có: %d  |  Không có xe: %d",
                preview.path("totalActiveHouseholds").asInt(), preview.path("toGenerateCount").asInt(),
                preview.path("skippedExistingCount").asInt(), preview.path("skippedNoVehicleCount").asInt()));
        Label total = wrapped("Tổng phải thu mới: " + VndDisplay.format(preview.path("totalAmountDue")) + " VNĐ");
        total.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        VBox summary = new VBox(4, period, metrics, total);
        summary.setMinHeight(Region.USE_PREF_SIZE);
        summary.setPadding(new Insets(4, 0, 4, 0));
        TableView<JsonNode> households = new TableView<>();
        households.getColumns().addAll(List.of(Ui.col("Căn hộ",100,Ui.text("unitCode")),
                Ui.col("Mã hộ",180,Ui.text("householdCode")),Ui.col("Số xe",80,ParkingBillingDialogs::vehicleCount),
                Ui.col("Phải thu",140,n -> VndDisplay.format(n.path("amountDue"))),
                Ui.col("Kết quả",150,n -> n.path("alreadyExists").asBoolean()?"Đã có — bỏ qua":"Sinh mới")));
        households.getItems().setAll(Ui.list(preview.path("items")));
        households.setPrefHeight(180);
        households.setMinHeight(95);
        households.setPlaceholder(new Label("Không có hộ đủ điều kiện"));
        TableView<JsonNode> vehicles=vehicleTable();
        households.getSelectionModel().selectedItemProperty().addListener((o,old,row) ->
                vehicles.getItems().setAll(row==null?List.of():Ui.list(row.path("parkingItems"))));
        households.getSelectionModel().selectFirst();
        VBox content=new VBox(8,summary,households,new Label("Chọn hộ để xem chi tiết xe dự kiến"),vehicles);
        VBox.setVgrow(vehicles,Priority.ALWAYS);
        ButtonType generate=new ButtonType("Xác nhận sinh nghĩa vụ",ButtonBar.ButtonData.OK_DONE);
        return dialog("Xem trước phí gửi xe",content,generate,ButtonType.CANCEL).showAndWait().filter(generate::equals).isPresent();
    }

    private static TableView<JsonNode> vehicleTable() {
        TableView<JsonNode> t=new TableView<>();
        t.setPlaceholder(new Label("Không có chi tiết phương tiện"));
        t.setMinHeight(120);
        t.getColumns().addAll(List.of(Ui.col("Biển số",145,Ui.text("plateNumber")),
                Ui.col("Loại xe",105,Ui.text("vehicleTypeCode")),Ui.col("ID xe",75,Ui.text("vehicleId")),
                Ui.col("Đăng ký",80,Ui.text("registrationId")),Ui.col("Chính sách",85,Ui.text("feePolicyId")),
                Ui.col("Đơn giá (VNĐ)",140,n -> VndDisplay.format(n.path("unitPriceSnapshot"))),Ui.col("Phí (VNĐ)",140,n -> VndDisplay.format(n.path("amountDue")))));
        return t;
    }
    private static void show(String title,String note,JsonNode rows) {
        TableView<JsonNode> table=vehicleTable();
        table.getItems().setAll(Ui.list(rows));
        Label label=wrapped(note);
        VBox content=new VBox(8,label,table);
        VBox.setVgrow(table,Priority.ALWAYS);
        dialog(title,content,ButtonType.CLOSE).showAndWait();
    }
    private static Label wrapped(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    private static Dialog<ButtonType> dialog(String title,VBox content,ButtonType... types) {
        Dialog<ButtonType> d=new Dialog<>();
        d.setTitle(title);
        d.getDialogPane().getButtonTypes().addAll(types);
        d.setResultConverter(b -> b);
        var bounds = Screen.getPrimary().getVisualBounds();
        content.setPrefSize(Math.min(960, Math.max(320, bounds.getWidth() - 100)),
                Math.min(530, Math.max(280, bounds.getHeight() - 160)));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setPrefViewportWidth(content.getPrefWidth());
        scroll.setPrefViewportHeight(content.getPrefHeight());
        d.getDialogPane().setContent(scroll);
        d.setResizable(true);
        return d;
    }
}
