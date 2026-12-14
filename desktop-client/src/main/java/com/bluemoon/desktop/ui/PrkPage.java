package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.*;
import java.util.function.Supplier;

/** PRK list: capture filters on FX thread; serialize requests and clear stale selections. */
final class PrkPage extends BorderPane {
    final TableView<JsonNode> table = new TableView<>();
    private final Label count = new Label();
    private final Button previous = new Button("‹ Trước"), next = new Button("Sau ›");
    private final Session session;
    private final String path;
    private final Supplier<Map<String,Object>> filters;
    private Map<String,Object> applied = Map.of();
    private int page, pages;
    private boolean busy;

    PrkPage(Session session, String path, List<TableColumn<JsonNode,String>> columns,
            Supplier<Map<String,Object>> filters) {
        this.session = session;
        this.path = path;
        this.filters = filters;
        table.getColumns().addAll(columns);
        table.setPlaceholder(new Label("Không có dữ liệu"));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        setPadding(new Insets(12));
        setCenter(table);
        setBottom(new HBox(8, previous, count, next));
        previous.setOnAction(e -> { if (!busy && page > 0) load(page - 1); });
        next.setOnAction(e -> { if (!busy && page + 1 < pages) load(page + 1); });
        navigation();
    }
    void toolbar(Node node) {
        setTop(node);
        BorderPane.setMargin(node, new Insets(0,0,8,0));
    }
    void search() {
        if (busy) return;
        applied = new LinkedHashMap<>(filters.get());
        load(0);
    }
    void refresh() { if (!busy) load(page); }
    JsonNode selected() { return table.getSelectionModel().getSelectedItem(); }
    JsonNode require(String... statuses) {
        if (busy) return null;
        JsonNode row = selected();
        if (row == null) { Ui.info("Vui lòng chọn một dòng"); return null; }
        if (statuses.length > 0 && !Arrays.asList(statuses).contains(row.path("status").asText())) {
            Ui.info("Thao tác không phù hợp với trạng thái hiện tại"); return null;
        }
        return row;
    }
    void mutate(Ui.Call<JsonNode> call) {
        if (busy) return;
        lock(true);
        Ui.async(call, result -> {
            lock(false);
            search();
            String warning = result.path("warning").asText("");
            Ui.info("Thao tác thành công" + (warning.isBlank() ? "" : "\n" + warning));
        }, ex -> {
            lock(false);
            // On any failure discard possibly stale versions before another action.
            search();
            Ui.error(ex.fullMessage());
        });
    }
    private void load(int target) {
        Map<String,Object> query = new LinkedHashMap<>(applied);
        query.put("page",target); query.put("size",20);
        table.getItems().clear();
        lock(true);
        Ui.async(() -> session.api().get(path,query), result -> {
            pages = result.path("totalPages").asInt();
            if (target > 0 && target >= pages) { lock(false); load(Math.max(0,pages-1)); return; }
            page = target;
            table.getItems().setAll(Ui.list(result.path("content")));
            count.setText("Trang " + (page+1) + "/" + Math.max(1,pages)
                    + " (" + result.path("totalElements").asLong() + " bản ghi)");
            lock(false);
        }, ex -> {
            page = pages = 0;
            count.setText("Không tải được dữ liệu");
            lock(false); Ui.error(ex.fullMessage());
        });
    }
    private void lock(boolean value) {
        busy = value;
        table.setDisable(value);
        if (getTop()!=null) getTop().setDisable(value);
        navigation();
    }
    private void navigation() {
        previous.setDisable(busy || page == 0);
        next.setDisable(busy || page + 1 >= pages);
    }
}
