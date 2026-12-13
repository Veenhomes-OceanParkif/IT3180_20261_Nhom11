package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.FormDialog.Field;
import com.bluemoon.desktop.ui.FormDialog.Option;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Consumer;

/** UC-PRK-001..003. Backend remains the authority for permissions and lifecycle rules. */
public final class PrkView extends TabPane {
    private static final String VEH = "/api/v1/prk/vehicles";
    private static final String REG = "/api/v1/prk/registrations";
    private static final String CARD = "/api/v1/prk/cards";
    private static final String UNIT = "/api/v1/hom/units";
    private static final List<Option> LOSS = List.of(new Option("LOST","Báo mất"),new Option("DISABLED","Vô hiệu hóa"));
    private final Session session;

    public PrkView(Session session) {
        this.session = session;
        setTabClosingPolicy(TabClosingPolicy.UNAVAILABLE);
        PrkPage vehicles = vehicles(), registrations = registrations(), cards = cards();
        getTabs().addAll(new Tab("Phương tiện", vehicles),new Tab("Đăng ký xe", registrations),new Tab("Thẻ xe",cards));
        getSelectionModel().selectedItemProperty().addListener((obs,old,tab) -> {
            if (tab != null) ((PrkPage) tab.getContent()).refresh();
        });
        vehicles.search();
    }

    /** Reload on return from another module, rather than showing an old cached table. */
    public void refreshSelected() {
        Tab tab = getSelectionModel().getSelectedItem();
        if (tab != null) ((PrkPage) tab.getContent()).refresh();
    }

    private PrkPage vehicles() {
        TextField plate = text("Biển số"), unit = text("ID căn hộ");
        ComboBox<String> status = statuses("ACTIVE","INACTIVE");
        PrkPage p = new PrkPage(session,VEH,vehicleColumns(),
                () -> query("plate",plate.getText().trim(),"unitId",unit.getText().trim(),"status",status.getValue()));
        p.toolbar(new VBox(8,new FlowPane(8,8,plate,unit,status,button("Tìm / tải lại",p::search)),
                new FlowPane(8,8,button("Thêm xe",() -> createVehicle(p)),
                        button("Sửa",() -> editVehicle(p)),
                        button("Ngừng sử dụng",() -> {
                            JsonNode row = p.require("ACTIVE"); if(row==null)return;
                            form("Ngừng sử dụng phương tiện",List.of(date("effectiveOn","Ngày hiệu lực"),Field.text("reason","Lý do")),body -> {
                                body.put("status","INACTIVE"); version(body,row);
                                if(Ui.confirm("Ngừng xe và vô hiệu hóa thẻ đang cấp?"))
                                    p.mutate(() -> session.api().patch(path(VEH,row)+"/deactivate",body));
                            });
                        }),
                        button("Lịch sử trạng thái",() -> history(p,VEH,false)),
                        button("Lịch sử thông tin",() -> history(p,VEH,true)))));
        return p;
    }

    private void createVehicle(PrkPage p) {
        chooseUnit(unit -> vehicleTypes(types -> form("Thêm xe — "+unit.path("unitCode").asText(),vehicleFields(null,types),body -> {
            body.put("unitId",unit.path("id").asLong());
            boolean empty = !unit.path("occupied").asBoolean();
            if(empty && !Ui.confirm("Căn hộ chưa có hộ ACTIVE. Bạn có chắc chắn muốn lưu?")) return;
            body.put("confirmWithoutActiveHousehold",empty);
            p.mutate(() -> session.api().post(VEH,body));
        })));
    }

    private void editVehicle(PrkPage p) {
        JsonNode row = p.require(); if(row==null)return;
        vehicleTypes(types -> {
            List<Field> fields = new ArrayList<>(vehicleFields(row,types));
            fields.add(date("effectiveOn","Ngày hiệu lực"));
            form("Sửa xe — "+row.path("plateNumber").asText(),fields,body -> {
                version(body,row);
                p.mutate(() -> session.api().put(path(VEH,row),body));
            });
        });
    }
    private void vehicleTypes(Consumer<List<Option>> action) {
        Ui.async(() -> session.api().get(VEH+"/types",null), data -> {
            List<Option> types = Ui.list(data).stream().map(n ->
                    new Option(n.path("code").asText(),n.path("name").asText())).toList();
            if(types.isEmpty()) Ui.error("Không có danh mục loại phương tiện");
            else action.accept(types);
        });
    }
    private List<Field> vehicleFields(JsonNode row,List<Option> types) {
        return List.of(Field.text("plateNumber","Biển số").required().value(value(row,"plateNumber")),
                Field.combo("vehicleTypeCode","Loại xe",types).required().value(row==null?types.get(0).value():value(row,"vehicleTypeCode")),
                Field.text("brand","Hãng xe").value(value(row,"brand")),
                Field.text("color","Màu sắc").value(value(row,"color")));
    }

    private PrkPage registrations() {
        TextField vehicle = text("ID xe"), unit = text("ID căn hộ");
        ComboBox<String> status = statuses("PENDING","APPROVED","REJECTED","CANCELLED");
        PrkPage p = new PrkPage(session,REG,registrationColumns(),
                () -> query("vehicleId",vehicle.getText().trim(),"unitId",unit.getText().trim(),"status",status.getValue()));
        p.toolbar(new VBox(8,new FlowPane(8,8,vehicle,unit,status,button("Tìm / tải lại",p::search)),
                new FlowPane(8,8,button("Tiếp nhận đăng ký",() -> chooseVehicle(row -> {
                    if(Ui.confirm("Tạo đăng ký cho xe "+row.path("plateNumber").asText()+"?"))
                        p.mutate(() -> session.api().post(REG,Map.of("vehicleId",row.path("id").asLong())));
                })),
                button("Phê duyệt",() -> registrationAction(p,"approve","Phê duyệt",List.of(date("effectiveFrom","Ngày hiệu lực")),"PENDING")),
                button("Từ chối",() -> registrationAction(p,"reject","Từ chối",List.of(Field.text("rejectionReason","Lý do từ chối").required()),"PENDING")),
                button("Hủy đăng ký",() -> registrationAction(p,"cancel","Hủy đăng ký (ngừng xe và vô hiệu hóa thẻ nếu đã duyệt)",
                        List.of(date("effectiveOn","Ngày hiệu lực"),Field.text("cancellationReason","Lý do hủy")),"PENDING","APPROVED")),
                button("Lịch sử",() -> history(p,REG,false)),
                button("Xem xe",() -> showRelated(p,VEH,"vehicleId")))));
        return p;
    }

    private void registrationAction(PrkPage p,String endpoint,String title,List<Field> fields,String... statuses) {
        JsonNode row = p.require(statuses); if(row==null)return;
        form(title+" #"+row.path("id").asText(),fields,body -> {
            version(body,row);
            if(Ui.confirm("Xác nhận "+title+"?")) p.mutate(() -> session.api().post(path(REG,row)+"/"+endpoint,body));
        });
    }

    private PrkPage cards() {
        TextField vehicle = text("ID xe"), reg = text("ID đăng ký"), number = text("Số thẻ");
        ComboBox<String> status = statuses("ISSUED","REVOKED","LOST","DISABLED");
        PrkPage p = new PrkPage(session,CARD,List.of(
                Ui.col("ID",60,Ui.text("id")),Ui.col("Số thẻ",145,Ui.text("cardNumber")),
                Ui.col("ID xe",80,Ui.text("vehicleId")),Ui.col("ID đăng ký",100,Ui.text("registrationId")),
                Ui.col("Trạng thái",110,Ui.text("status")),Ui.col("Ngày cấp",110,Ui.date("issuedAt")),
                Ui.col("Người cấp (ID)",100,Ui.text("issuedBy")),Ui.col("Thay thẻ (ID)",100,Ui.text("replacesCardId"))),
                () -> query("vehicleId",vehicle.getText().trim(),"registrationId",reg.getText().trim(),
                        "cardNumber",number.getText().trim(),"status",status.getValue()));
        p.toolbar(new VBox(8,new FlowPane(8,8,vehicle,reg,number,status,button("Tìm / tải lại",p::search)),
                new FlowPane(8,8,button("Cấp thẻ",() -> chooseRegistration(row ->
                        form("Cấp thẻ — đăng ký #"+row.path("id").asText(),List.of(Field.text("cardNumber","Số thẻ").required()),body -> {
                            body.put("registrationId",row.path("id").asLong());
                            p.mutate(() -> session.api().post(CARD,body));
                        }))),
                        button("Thu hồi",() -> cardAction(p,"revoke","Thu hồi thẻ",List.of(Field.text("reason","Lý do")),"ISSUED")),
                        button("Báo mất / Vô hiệu hóa",() -> cardAction(p,"disable","Báo mất / Vô hiệu hóa",
                                List.of(Field.combo("status","Trạng thái",LOSS).required().value("LOST"),Field.text("reason","Lý do")),"ISSUED")),
                        button("Cấp lại",() -> replace(p)),
                        button("Lịch sử",() -> history(p,CARD,false)),
                        button("Xem xe",() -> showRelated(p,VEH,"vehicleId")))));
        return p;
    }
    private void replace(PrkPage p) {
        JsonNode row=p.require("ISSUED","LOST","DISABLED"); if(row==null)return;
        String status=row.path("status").asText();
        List<Option> options="ISSUED".equals(status)?LOSS:LOSS.stream().filter(o -> status.equals(o.value())).toList();
        cardAction(p,"replace","Cấp lại thẻ",List.of(Field.text("newCardNumber","Số thẻ mới").required(),
                Field.combo("oldCardStatus","Trạng thái thẻ cũ",options).required().value(options.get(0).value()),
                Field.text("reason","Lý do")),"ISSUED","LOST","DISABLED");
    }
    private void cardAction(PrkPage p,String endpoint,String title,List<Field> fields,String... statuses) {
        JsonNode row=p.require(statuses); if(row==null)return;
        form(title+" — "+row.path("cardNumber").asText(),fields,body -> {
            version(body,row);
            if(Ui.confirm("Xác nhận "+title+"?")) p.mutate(() -> session.api().post(path(CARD,row)+"/"+endpoint,body));
        });
    }

    private void chooseUnit(Consumer<JsonNode> choice) {
        TextField search=text("Mã căn hộ");
        PrkPage picker = new PrkPage(session,UNIT,List.of(Ui.col("ID",70,Ui.text("id")),
                Ui.col("Căn hộ",140,Ui.text("unitCode")),Ui.col("Loại",120,Ui.text("unitType")),
                Ui.col("Cư trú",110,n -> n.path("occupied").asBoolean()?"Đang ở":"Trống")),
                () -> query("keyword",search.getText().trim()));
        picker.toolbar(new HBox(8,search,button("Tìm",picker::search)));
        choose("Chọn căn hộ",picker,choice);
    }
    private void chooseVehicle(Consumer<JsonNode> choice) {
        TextField search=text("Biển số");
        PrkPage picker=new PrkPage(session,VEH,vehicleColumns(),() -> query("plate",search.getText().trim(),"status","INACTIVE"));
        picker.toolbar(new HBox(8,search,button("Tìm",picker::search)));
        choose("Chọn xe chưa hoạt động",picker,choice);
    }
    private void chooseRegistration(Consumer<JsonNode> choice) {
        TextField search=text("ID xe");
        PrkPage picker=new PrkPage(session,REG,registrationColumns(),
                () -> query("vehicleId",search.getText().trim(),"status","APPROVED"));
        picker.toolbar(new HBox(8,search,button("Tìm",picker::search)));
        choose("Chọn đăng ký đã duyệt",picker,choice);
    }
    private void choose(String title,PrkPage picker,Consumer<JsonNode> action) {
        Dialog<JsonNode> dialog=new Dialog<>();
        dialog.setTitle(title);
        dialog.getDialogPane().setContent(picker);
        picker.setPrefSize(900,420);
        ButtonType select=new ButtonType("Chọn",ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(select,ButtonType.CANCEL);
        dialog.getDialogPane().lookupButton(select).disableProperty().bind(
                picker.table.getSelectionModel().selectedItemProperty().isNull().or(picker.table.disableProperty()));
        dialog.setResultConverter(b -> b==select?picker.selected():null);
        picker.search();
        dialog.showAndWait().ifPresent(action);
    }
    private void showRelated(PrkPage p,String base,String key) {
        JsonNode row=p.require(); if(row==null)return;
        long id=row.path(key).asLong();
        Ui.async(() -> session.api().get(base+"/"+id,null),n -> Ui.info(
                "Xe #"+n.path("id").asText()+"\nBiển số: "+n.path("plateNumber").asText()+
                "\nCăn hộ: "+n.path("unitCode").asText()+"\nLoại: "+n.path("vehicleTypeCode").asText()+
                "\nTrạng thái: "+n.path("status").asText()));
    }
    private void history(PrkPage p,String base,boolean details) {
        JsonNode row=p.require(); if(row==null)return;
        List<TableColumn<JsonNode,String>> cols = new ArrayList<>();
        if(details) cols.addAll(List.of(Ui.col("ID căn hộ",80,Ui.text("unitId")),Ui.col("Biển số",130,Ui.text("plateNumber")),
                Ui.col("Loại xe",100,Ui.text("vehicleTypeCode")),Ui.col("Hãng",100,Ui.text("brand")),Ui.col("Màu",90,Ui.text("color"))));
        else cols.addAll(List.of(Ui.col("Trước",100,Ui.text("previousStatus")),Ui.col("Sau",100,Ui.text("newStatus"))));
        cols.addAll(List.of(Ui.col("Hiệu lực",100,Ui.date("effectiveOn")),Ui.col("Ghi nhận",180,Ui.text("recordedAt")),
                Ui.col("Người thực hiện",140,Ui.text("changedByUsername")),Ui.col("Lý do",180,Ui.text("reason"))));
        PrkPage history=new PrkPage(session,path(base,row)+(details?"/details-history":"/status-history"),cols,Map::of);
        Dialog<Void> dialog=new Dialog<>();
        dialog.setTitle("Lịch sử #"+row.path("id").asText());
        history.setPrefSize(1000,420);
        dialog.getDialogPane().setContent(history);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        history.search();
        dialog.showAndWait();
    }

    private static List<TableColumn<JsonNode,String>> vehicleColumns() {
        return List.of(Ui.col("ID",55,Ui.text("id")),Ui.col("Căn hộ",95,Ui.text("unitCode")),
                Ui.col("Biển số",130,Ui.text("plateNumber")),Ui.col("Loại xe",105,Ui.text("vehicleTypeCode")),
                Ui.col("Hãng",120,Ui.text("brand")),Ui.col("Màu",100,Ui.text("color")),Ui.col("Trạng thái",100,Ui.text("status")));
    }
    private static List<TableColumn<JsonNode,String>> registrationColumns() {
        return List.of(Ui.col("ID",55,Ui.text("id")),Ui.col("ID xe",75,Ui.text("vehicleId")),
                Ui.col("ID căn hộ",90,Ui.text("unitId")),Ui.col("Trạng thái",110,Ui.text("status")),
                Ui.col("Hiệu lực từ",100,Ui.date("effectiveFrom")),Ui.col("Hiệu lực đến",100,Ui.date("effectiveTo")),
                Ui.col("Người xử lý (ID)",120,Ui.text("reviewedBy")),Ui.col("Lý do từ chối",160,Ui.text("rejectionReason")),
                Ui.col("Lý do hủy",150,Ui.text("cancellationReason")));
    }

    private static void form(String title,List<Field> fields,Consumer<Map<String,Object>> action) { FormDialog.show(title,fields).ifPresent(action); }
    private static String value(JsonNode row,String field) { return row==null?"":row.path(field).asText(""); }
    private static String path(String base,JsonNode row) { return base+"/"+row.path("id").asLong(); }
    private static void version(Map<String,Object> body,JsonNode row) { body.put("version",row.path("version").asLong()); }
    private static Field date(String key,String label) { return Field.date(key,label).required().value(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString()); }
    private static TextField text(String hint) { TextField t=new TextField();t.setPromptText(hint);t.setPrefWidth(150);return t; }
    private static Button button(String title,Runnable action) { Button b=new Button(title);b.setOnAction(e -> action.run());return b; }
    private static ComboBox<String> statuses(String... values) {
        ComboBox<String> c=new ComboBox<>();c.getItems().add("Tất cả");c.getItems().addAll(values);c.getSelectionModel().selectFirst();return c;
    }
    private static Map<String,Object> query(Object... pairs) {
        Map<String,Object> q=new LinkedHashMap<>();
        for(int i=0;i<pairs.length;i+=2) if(pairs[i+1]!=null && !"Tất cả".equals(pairs[i+1]) && !pairs[i+1].toString().isBlank())
            q.put((String)pairs[i],pairs[i+1]);
        return q;
    }
}
