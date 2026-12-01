package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * Khung chính sau đăng nhập. Tab hiển thị theo vai trò (RBAC):
 *  - ADMIN: Tài khoản (AAS), Nhân sự (HRM), Cư dân & căn hộ (HOM)
 *  - RESIDENT_MANAGER: Cư dân & căn hộ (HOM)
 *  - ACCOUNTANT: Cư dân & căn hộ (HOM, chỉ xem)
 */
public class MainView extends BorderPane {

    public MainView(Session session, Runnable onLogout) {
        Label who = new Label(session.fullName() + "  (" + Ui.roleLabel(session.role()) + ")");
        who.setStyle("-fx-font-weight: bold;");
        Button profile = new Button("Hồ sơ cá nhân");
        profile.setOnAction(e -> AccountDialogs.editProfile(session));
        Button pwd = new Button("Đổi mật khẩu");
        pwd.setOnAction(e -> AccountDialogs.changePassword(session, false));
        Button logout = new Button("Đăng xuất");
        logout.setOnAction(e -> {
            // Ghi Audit LOGOUT rồi quay về màn hình đăng nhập kể cả khi gọi API lỗi
            Ui.async(() -> session.api().post("/api/v1/auth/logout", null), r -> onLogout.run(), ex -> onLogout.run());
        });
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox top = new HBox(8, who, spacer, profile, pwd, logout);
        top.setAlignment(Pos.CENTER_LEFT);
        top.setPadding(new Insets(8, 12, 8, 12));
        top.setStyle("-fx-background-color: #eef2f7;");
        setTop(top);

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        if (session.isAdmin()) {
            tabs.getTabs().add(new Tab("Tài khoản", new AccountsView(session)));
            tabs.getTabs().add(new Tab("Nhân sự", new HrmView(session)));
        }
        tabs.getTabs().add(new Tab("Cư dân & căn hộ", new HomView(session)));
        setCenter(tabs);
    }
}
