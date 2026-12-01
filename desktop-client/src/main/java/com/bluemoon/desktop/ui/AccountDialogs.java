package com.bluemoon.desktop.ui;

import com.bluemoon.desktop.api.Session;
import com.bluemoon.desktop.ui.FormDialog.Field;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Đổi mật khẩu (UC-AAS đổi mật khẩu) và cập nhật hồ sơ cá nhân. Dùng chung cho mọi vai trò. */
public final class AccountDialogs {

    private AccountDialogs() {}

    /** @return true nếu đổi mật khẩu thành công (token mới đã được áp dụng). */
    public static boolean changePassword(Session session, boolean forced) {
        String title = forced ? "Bạn phải đổi mật khẩu trong lần đăng nhập đầu tiên" : "Đổi mật khẩu";
        var res = FormDialog.show(title, List.of(
                Field.password("currentPassword", "Mật khẩu hiện tại").required(),
                Field.password("newPassword", "Mật khẩu mới (tối thiểu 8 ký tự)").required()
                        .pattern(".{8,}", "phải có ít nhất 8 ký tự"),
                Field.password("confirmNewPassword", "Nhập lại mật khẩu mới").required()));
        if (res.isEmpty()) return false;
        Map<String, Object> body = res.get();
        if (!body.get("newPassword").equals(body.get("confirmNewPassword"))) {
            Ui.error("Mật khẩu mới và mật khẩu xác nhận không khớp");
            return changePassword(session, forced);
        }
        try {
            var data = session.api().post("/api/v1/me/change-password", body);
            session.applyNewLogin(data);
            Ui.info("Đổi mật khẩu thành công");
            return true;
        } catch (com.bluemoon.desktop.api.ApiException ex) {
            Ui.error(ex.fullMessage());
            return changePassword(session, forced);
        }
    }

    public static void editProfile(Session session) {
        try {
            var me = session.api().get("/api/v1/me", null);
            FormDialog.show("Hồ sơ cá nhân (" + me.path("username").asText() + " - "
                            + Ui.roleLabel(me.path("role").asText()) + ")", List.of(
                    Field.text("fullName", "Họ tên").required().value(me.path("fullName").asText()),
                    Field.text("phone", "Số điện thoại").value(me.path("phone").asText(""))
                            .pattern("\\d{10}", "phải đúng 10 chữ số"),
                    Field.text("email", "Email").value(me.path("email").asText(""))
                            .pattern("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", "không đúng định dạng")
            )).ifPresent(body -> Ui.async(() -> session.api().put("/api/v1/me", new LinkedHashMap<>(body)),
                    r -> Ui.info("Cập nhật hồ sơ thành công")));
        } catch (com.bluemoon.desktop.api.ApiException ex) {
            Ui.error(ex.fullMessage());
        }
    }
}
