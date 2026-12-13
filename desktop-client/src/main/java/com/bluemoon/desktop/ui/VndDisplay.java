package com.bluemoon.desktop.ui;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Display only: never changes API values or performs billing calculations. */
final class VndDisplay {
    private VndDisplay() {}

    static String format(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return "—";
        String raw = node.asText();
        try {
            BigDecimal value = new BigDecimal(raw).stripTrailingZeros();
            DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
            symbols.setGroupingSeparator('.');
            symbols.setDecimalSeparator(',');
            DecimalFormat format = new DecimalFormat(value.scale() <= 0 ? "#,##0" : "#,##0.00", symbols);
            return format.format(value);
        } catch (NumberFormatException ex) {
            return raw;
        }
    }
}
