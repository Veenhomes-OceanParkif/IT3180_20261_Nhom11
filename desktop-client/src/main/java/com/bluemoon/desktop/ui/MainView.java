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
 *  - ADMIN: Tài khoản (AAS), Nhật ký thao tác (AAS), Nhân sự (HRM), Chính sách phí (FIN), Cư dân & căn hộ (HOM - chỉ xem/xuất), Tra cứu tổng hợp (REP)
 *  - RESIDENT_MANAGER: Cư dân & căn hộ (HOM), Tra cứu tổng hợp (REP)
 *  - ACCOUNTANT: Chính sách phí (FIN - quản lý loại khoản thu & xem chính sách), Cư dân & căn hộ (HOM - chỉ xem/xuất), Tra cứu tổng hợp (REP)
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
        java.util.function.Consumer<String> selectTabByTitle = title -> {
            for (Tab t : tabs.getTabs()) {
                if (title.equals(t.getText())) {
                    tabs.getSelectionModel().select(t);
                    break;
                }
            }
        };
        if (session.isAdmin()) {
            tabs.getTabs().add(new Tab("Tài khoản", new AccountsView(session)));
            tabs.getTabs().add(new Tab("Nhật ký thao tác", new AuditLogsView(session)));
            tabs.getTabs().add(new Tab("Nhân sự", new HrmView(session)));
        }
        if (session.isAdmin() || session.isAccountant()) {
            tabs.getTabs().add(new Tab("Chính sách phí", new FeePolicyView(session)));
            tabs.getTabs().add(new Tab("Thu phí & Công nợ", new FinOperationsView(session)));
        }
        tabs.getTabs().add(new Tab("Cư dân & căn hộ", new HomView(session)));
        if (session.canWriteHom()) {
            tabs.getTabs().add(new Tab("Quản lý gửi xe", new PrkView(session)));
        }
        if (session.isAdmin() || session.canWriteHom()) {
            tabs.getTabs().add(new Tab("Báo cáo cư dân", new ResidentReportView(session)));
        }
        tabs.getTabs().add(new Tab("Tra cứu tổng hợp", new UnifiedSearchView(session, selectTabByTitle)));
        tabs.getTabs().add(new Tab("Xuất báo cáo", new ReportExportView(session)));
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            if (selected != null && selected.getContent() instanceof PrkView prk) {
                prk.refreshSelected();
            }
        });
        setCenter(tabs);
    }
}
