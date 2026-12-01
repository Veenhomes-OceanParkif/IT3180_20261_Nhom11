package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.util.List;
import java.util.function.IntFunction;

/**
 * Khung danh sách có phân trang: thanh công cụ ở trên, bảng ở giữa, bộ chuyển trang ở dưới.
 * Backend trả Page của Spring: data.content, totalElements, totalPages.
 */
public class PagedPane extends BorderPane {

    private final TableView<JsonNode> table = new TableView<>();
    private final Label pageLabel = new Label();
    private final Button prev = new Button("‹ Trước");
    private final Button next = new Button("Sau ›");
    private final IntFunction<Ui.Call<JsonNode>> loader;
    private int page = 0;
    private int totalPages = 1;

    public PagedPane(List<TableColumn<JsonNode, String>> columns, IntFunction<Ui.Call<JsonNode>> loader) {
        this.loader = loader;
        table.getColumns().addAll(columns);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("Không có dữ liệu"));
        setCenter(table);

        prev.setOnAction(e -> {
            if (page > 0) {
                page--;
                reload();
            }
        });
        next.setOnAction(e -> {
            if (page + 1 < totalPages) {
                page++;
                reload();
            }
        });
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(8, spacer, prev, pageLabel, next);
        bar.setAlignment(Pos.CENTER_RIGHT);
        bar.setPadding(new Insets(8, 0, 0, 0));
        setBottom(bar);
    }

    public void setToolbar(Node toolbar) {
        BorderPane.setMargin(toolbar, new Insets(0, 0, 8, 0));
        setTop(toolbar);
    }

    public JsonNode selected() {
        return table.getSelectionModel().getSelectedItem();
    }

    /** Về trang đầu rồi tải lại (dùng khi đổi bộ lọc). */
    public void search() {
        page = 0;
        reload();
    }

    public void reload() {
        Ui.async(loader.apply(page), data -> {
            table.getItems().setAll(Ui.list(data.path("content")));
            totalPages = Math.max(1, data.path("totalPages").asInt(1));
            pageLabel.setText("Trang " + (page + 1) + "/" + totalPages
                    + "  (" + data.path("totalElements").asLong(0) + " bản ghi)");
            prev.setDisable(page == 0);
            next.setDisable(page + 1 >= totalPages);
        }, (ApiException ex) -> {
            table.getItems().clear();
            Ui.error(ex.fullMessage());
        });
    }

    /** Hỏi chọn dòng trước khi thao tác; trả null và báo nếu chưa chọn. */
    public JsonNode requireSelection() {
        JsonNode n = selected();
        if (n == null) Ui.info("Vui lòng chọn một dòng trong danh sách");
        return n;
    }
}
