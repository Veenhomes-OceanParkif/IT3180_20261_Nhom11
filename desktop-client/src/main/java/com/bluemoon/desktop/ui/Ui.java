package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.scene.control.*;
import javafx.beans.property.SimpleStringProperty;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/** Tiện ích giao diện dùng chung: thông báo tiếng Việt, gọi API nền, định dạng hiển thị. */
public final class Ui {

    public interface Call<T> {
        T run() throws ApiException;
    }

    /** Gọi khi gặp 401 (token hết hạn) để quay lại màn hình đăng nhập. */
    public static Runnable onSessionExpired = () -> { };

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Ui() {}

    /** Chạy API ở luồng nền, kết quả/ lỗi trả về luồng giao diện. */
    public static <T> void async(Call<T> call, Consumer<T> onOk) {
        async(call, onOk, null);
    }

    public static <T> void async(Call<T> call, Consumer<T> onOk, Consumer<ApiException> onFail) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return call.run();
            }
        };
        task.setOnSucceeded(e -> onOk.accept(task.getValue()));
        task.setOnFailed(e -> {
            Throwable t = task.getException();
            ApiException ex = t instanceof ApiException a ? a
                    : new ApiException(0, "Lỗi không xác định: " + t.getMessage(), null);
            if (ex.getStatus() == 401) {
                onSessionExpired.run();
                return;
            }
            if (onFail != null) onFail.accept(ex);
            else error(ex.fullMessage());
        });
        Thread th = new Thread(task, "api-call");
        th.setDaemon(true);
        th.start();
    }

    public static java.util.List<JsonNode> list(JsonNode arr) {
        java.util.List<JsonNode> out = new java.util.ArrayList<>();
        arr.forEach(out::add);
        return out;
    }

    public static void error(String message) {
        alert(Alert.AlertType.ERROR, "Lỗi", message);
    }

    public static void info(String message) {
        alert(Alert.AlertType.INFORMATION, "Thông báo", message);
    }

    private static void alert(Alert.AlertType type, String title, String message) {
        Runnable r = () -> {
            Alert a = new Alert(type, message, ButtonType.OK);
            a.setTitle(title);
            a.setHeaderText(null);
            a.showAndWait();
        };
        if (Platform.isFxApplicationThread()) r.run();
        else Platform.runLater(r);
    }

    /** Hộp thoại xác nhận trước khi lưu/xóa (SRS 4.1). */
    public static boolean confirm(String message) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.YES, ButtonType.NO);
        a.setTitle("Xác nhận");
        a.setHeaderText(null);
        Optional<ButtonType> r = a.showAndWait();
        return r.isPresent() && r.get() == ButtonType.YES;
    }

    // ---------------------------------------------------------------- bảng
    public static TableColumn<JsonNode, String> col(String title, double width, Function<JsonNode, String> f) {
        TableColumn<JsonNode, String> c = new TableColumn<>(title);
        c.setPrefWidth(width);
        c.setCellValueFactory(cd -> new SimpleStringProperty(f.apply(cd.getValue())));
        return c;
    }

    public static Function<JsonNode, String> text(String field) {
        return n -> n.path(field).isMissingNode() || n.path(field).isNull() ? "" : n.path(field).asText();
    }

    public static Function<JsonNode, String> date(String field) {
        return n -> dmy(n.path(field).asText(""));
    }

    // ---------------------------------------------------------------- định dạng (SRS 3.5, 4.1)
    /** yyyy-MM-dd -> dd/MM/yyyy; chuỗi khác giữ nguyên. */
    public static String dmy(String iso) {
        if (iso == null || iso.length() < 10) return iso == null ? "" : iso;
        try {
            return LocalDate.parse(iso.substring(0, 10)).format(DMY);
        } catch (Exception e) {
            return iso;
        }
    }

    /** 0987654321 -> 0987.654.321 */
    public static String phone(String raw) {
        if (raw == null || raw.length() != 10) return raw == null ? "" : raw;
        return raw.substring(0, 4) + "." + raw.substring(4, 7) + "." + raw.substring(7);
    }

    public static String roleLabel(String role) {
        return switch (role) {
            case "ADMIN" -> "Quản trị viên";
            case "ACCOUNTANT" -> "Kế toán";
            case "RESIDENT_MANAGER" -> "Quản lý cư dân";
            default -> role;
        };
    }
}
