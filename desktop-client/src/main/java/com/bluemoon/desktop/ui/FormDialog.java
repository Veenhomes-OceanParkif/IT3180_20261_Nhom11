package com.bluemoon.desktop.ui;

import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * Hộp thoại nhập liệu tạo từ danh sách trường. Kiểm tra bắt buộc / định dạng cơ bản ngay tại trường
 * (báo rõ trường nào, sai gì), kết quả là Map JSON gửi thẳng lên API.
 */
public class FormDialog {

    public enum Kind { TEXT, PASSWORD, DATE, COMBO, INTEGER, DECIMAL, CHECKBOX }

    public record Option(Object value, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    public static class Field {
        final String key;
        final String label;
        final Kind kind;
        boolean required;
        String regex;
        String regexMessage;
        List<Option> options = List.of();
        Object initial;

        private Field(String key, String label, Kind kind) {
            this.key = key;
            this.label = label;
            this.kind = kind;
        }

        public static Field text(String key, String label) {
            return new Field(key, label, Kind.TEXT);
        }

        public static Field password(String key, String label) {
            return new Field(key, label, Kind.PASSWORD);
        }

        public static Field date(String key, String label) {
            return new Field(key, label, Kind.DATE);
        }

        public static Field integer(String key, String label) {
            return new Field(key, label, Kind.INTEGER);
        }

        public static Field decimal(String key, String label) {
            return new Field(key, label, Kind.DECIMAL);
        }

        public static Field combo(String key, String label, List<Option> options) {
            Field f = new Field(key, label, Kind.COMBO);
            f.options = options;
            return f;
        }

        public static Field checkbox(String key, String label) {
            return new Field(key, label, Kind.CHECKBOX);
        }

        public Field required() {
            this.required = true;
            return this;
        }

        public Field pattern(String regex, String message) {
            this.regex = regex;
            this.regexMessage = message;
            return this;
        }

        public Field value(Object v) {
            this.initial = v;
            return this;
        }
    }

    private FormDialog() {}

    /** Trả về Optional.empty() nếu người dùng hủy. */
    public static Optional<Map<String, Object>> show(String title, List<Field> fields) {
        Dialog<Map<String, Object>> dlg = new Dialog<>();
        dlg.setTitle(title);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button) dlg.getDialogPane().lookupButton(ButtonType.OK)).setText("Lưu");
        ((Button) dlg.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Hủy");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(16));
        Map<String, Control> controls = new LinkedHashMap<>();
        int row = 0;
        for (Field f : fields) {
            Label l = new Label(f.label + (f.required ? " *" : ""));
            Control c = switch (f.kind) {
                case PASSWORD -> new PasswordField();
                case DATE -> {
                    DatePicker dp = new DatePicker();
                    dp.setEditable(true);
                    dp.setPromptText("dd/mm/yyyy");
                    dp.setConverter(new javafx.util.StringConverter<>() {
                        final java.time.format.DateTimeFormatter fmt =
                                java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");

                        @Override
                        public String toString(LocalDate d) {
                            return d == null ? "" : d.format(fmt);
                        }

                        @Override
                        public LocalDate fromString(String s) {
                            try {
                                return s == null || s.isBlank() ? null : LocalDate.parse(s.trim(), fmt);
                            } catch (Exception e) {
                                return null;
                            }
                        }
                    });
                    if (f.initial != null && !f.initial.toString().isBlank()) {
                        dp.setValue(LocalDate.parse(f.initial.toString().substring(0, 10)));
                    }
                    yield dp;
                }
                case COMBO -> {
                    ComboBox<Option> cb = new ComboBox<>();
                    cb.getItems().addAll(f.options);
                    for (Option o : f.options) {
                        if (Objects.equals(o.value(), f.initial)) cb.setValue(o);
                    }
                    cb.setMaxWidth(Double.MAX_VALUE);
                    yield cb;
                }
                case CHECKBOX -> {
                    CheckBox chk = new CheckBox();
                    chk.setSelected(Boolean.TRUE.equals(f.initial));
                    yield chk;
                }
                default -> {
                    TextField tf = new TextField(f.initial == null ? "" : f.initial.toString());
                    tf.setPrefWidth(280);
                    yield tf;
                }
            };
            controls.put(f.key, c);
            grid.add(l, 0, row);
            grid.add(c, 1, row++);
        }
        dlg.getDialogPane().setContent(grid);

        // Chặn đóng hộp thoại khi dữ liệu sai: báo lỗi tại chỗ
        Button ok = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
        ok.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            String err = validate(fields, controls);
            if (err != null) {
                Ui.error(err);
                ev.consume();
            }
        });
        dlg.setResultConverter(bt -> bt == ButtonType.OK ? collect(fields, controls) : null);
        return dlg.showAndWait();
    }

    private static Object raw(Field f, Control c) {
        return switch (f.kind) {
            case DATE -> ((DatePicker) c).getValue();
            case COMBO -> ((ComboBox<?>) c).getValue();
            case CHECKBOX -> ((CheckBox) c).isSelected();
            default -> {
                String s = ((TextInputControl) c).getText();
                yield s == null ? "" : s.trim();
            }
        };
    }

    private static String validate(List<Field> fields, Map<String, Control> controls) {
        for (Field f : fields) {
            if (f.kind == Kind.CHECKBOX) continue;
            Object v = raw(f, controls.get(f.key));
            boolean empty = v == null || v.toString().isBlank();
            if (f.kind == Kind.DATE) {
                DatePicker dp = (DatePicker) controls.get(f.key);
                String typed = dp.getEditor().getText();
                if (v == null && typed != null && !typed.isBlank()) {
                    return f.label + ": ngày không hợp lệ, nhập theo dạng dd/mm/yyyy";
                }
            }
            if (empty) {
                if (f.required) return f.label + " không được để trống";
                continue;
            }
            if (f.regex != null && !v.toString().matches(f.regex)) return f.label + ": " + f.regexMessage;
            try {
                if (f.kind == Kind.INTEGER) Long.parseLong(v.toString());
                if (f.kind == Kind.DECIMAL) new BigDecimal(v.toString());
            } catch (NumberFormatException e) {
                return f.label + " phải là số";
            }
        }
        return null;
    }

    private static Map<String, Object> collect(List<Field> fields, Map<String, Control> controls) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Field f : fields) {
            Object v = raw(f, controls.get(f.key));
            if (f.kind == Kind.CHECKBOX) {
                out.put(f.key, Boolean.TRUE.equals(v));
                continue;
            }
            if (v == null || v.toString().isBlank()) continue;
            switch (f.kind) {
                case DATE -> out.put(f.key, v.toString());
                case COMBO -> {
                    Object val = ((Option) v).value();
                    if (val != null) out.put(f.key, val);
                }
                case INTEGER -> out.put(f.key, Long.parseLong(v.toString()));
                case DECIMAL -> out.put(f.key, new BigDecimal(v.toString()));
                default -> out.put(f.key, v.toString());
            }
        }
        return out;
    }
}
