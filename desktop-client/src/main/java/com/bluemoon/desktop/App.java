package com.bluemoon.desktop;

import com.bluemoon.desktop.api.ApiClient;
import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.AccountDialogs;
import com.bluemoon.desktop.ui.LoginView;
import com.bluemoon.desktop.ui.MainView;
import com.bluemoon.desktop.ui.Ui;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Ứng dụng Java Desktop (JavaFX) gọi Backend REST API qua HTTP(S), không kết nối trực tiếp CSDL (SRS 1.2, 4.3.5).
 * Địa chỉ backend: tham số -Dbluemoon.api=... hoặc biến môi trường BLUEMOON_API (mặc định http://localhost:8080).
 */
public class App extends Application {

    private Stage stage;
    private String baseUrl;

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        this.baseUrl = System.getProperty("bluemoon.api",
                System.getenv().getOrDefault("BLUEMOON_API", "http://localhost:8080"));
        stage.setTitle("BlueMoon - Quản lý chung cư");
        Ui.onSessionExpired = () -> showLogin("Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại");
        showLogin(null);
        stage.show();
    }

    private void showLogin(String notice) {
        ApiClient api = new ApiClient(baseUrl);
        StackPane root = new StackPane(new LoginView(api, notice, this::onLoggedIn));
        stage.setScene(new Scene(root, 520, 420));
    }

    private void onLoggedIn(Session session) {
        // Tài khoản mới / vừa reset phải đổi mật khẩu trước khi dùng (BR-AAS)
        if (session.mustChangePassword() && !AccountDialogs.changePassword(session, true)) {
            showLogin("Bạn cần đổi mật khẩu để tiếp tục sử dụng hệ thống");
            return;
        }
        stage.setScene(new Scene(new MainView(session, () -> showLogin(null)), 1200, 720));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
