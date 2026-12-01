package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.ApiClient;
import com.bluemoon.desktop.api.Session;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.util.Map;
import java.util.function.Consumer;

/** Đăng nhập (UC-AAS đăng nhập). Thông báo lỗi lấy nguyên văn từ backend (sai mật khẩu, tài khoản bị khóa 15 phút...). */
public class LoginView extends VBox {

    public LoginView(ApiClient api, String notice, Consumer<Session> onSuccess) {
        setAlignment(Pos.CENTER);
        setSpacing(10);
        setPadding(new Insets(40));
        setMaxWidth(360);

        Label title = new Label("BlueMoon - Quản lý chung cư");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
        TextField user = new TextField();
        user.setPromptText("Tên đăng nhập");
        PasswordField pass = new PasswordField();
        pass.setPromptText("Mật khẩu");
        Label msg = new Label(notice == null ? "" : notice);
        msg.setWrapText(true);
        msg.setStyle("-fx-text-fill: #b00020;");
        Button login = new Button("Đăng nhập");
        login.setDefaultButton(true);
        login.setMaxWidth(Double.MAX_VALUE);

        login.setOnAction(e -> {
            if (user.getText().isBlank() || pass.getText().isEmpty()) {
                msg.setText("Vui lòng nhập tên đăng nhập và mật khẩu");
                return;
            }
            login.setDisable(true);
            msg.setText("");
            Map<String, Object> body = Map.of("username", user.getText().trim(), "password", pass.getText());
            Ui.async(() -> api.post("/api/v1/auth/login", body), data -> {
                login.setDisable(false);
                onSuccess.accept(new Session(api, data));
            }, ex -> {
                login.setDisable(false);
                msg.setText(ex.fullMessage());
            });
        });
        getChildren().addAll(title, user, pass, login, msg);
    }
}
