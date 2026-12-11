package com.cityrecreation.controller;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The one place that classifies a space's access (D-18). Access fee, reservability and reservation fee are
 * independent. "Pay to play" covers any space where getting in or reserving costs money. A reservation needs
 * simulated payment details only when its reservation fee is above zero; the access fee is paid on site.
 */
final class SpaceAccess {

    private SpaceAccess() {}

    static boolean truthy(Object v) {
        String s = String.valueOf(v);
        return "true".equalsIgnoreCase(s) || "1".equals(s);
    }

    static BigDecimal money(Object v) {
        return v == null || String.valueOf(v).isEmpty() ? BigDecimal.ZERO : new BigDecimal(String.valueOf(v));
    }

    static boolean paid(Object fee) {
        return money(fee).signum() > 0;
    }

    /** Adds the derived text columns to a row that carries access_fee, is_reservable and reservation_fee. */
    static <V> Map<String, Object> describe(Map<String, V> row) {
        Map<String, Object> out = new LinkedHashMap<>(row);
        boolean reservable = truthy(row.get("is_reservable"));
        BigDecimal access = money(row.get("access_fee"));
        BigDecimal reserve = money(row.get("reservation_fee"));
        boolean payToPlay = access.signum() > 0 || reserve.signum() > 0;
        String entry = access.signum() > 0 ? dollars(access) + " access" : "Free access";
        String booking = !reservable ? "walk-in only"
                : reserve.signum() > 0 ? dollars(reserve) + " to reserve" : "free reservation";
        out.put("category", payToPlay ? "Pay to play" : reservable ? "Free to reserve" : "Open play");
        out.put("access_label", entry + " · " + booking);
        out.put("reservable", reservable);
        out.put("pay_to_play", payToPlay);
        return out;
    }

    private static String dollars(BigDecimal v) {
        return "$" + v.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }
}
