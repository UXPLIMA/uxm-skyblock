package com.uxplima.uxmskyblock.core.application.bank;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

public final class BankCurrencies {

    public static final String PRIMARY_MONEY = "VAULT";

    public static final String PRIMARY_COLUMN = "PRIMARY";

    public static final int PRIMARY_SCALE = 2;

    private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,32}");

    private static final Set<String> RESERVED = Set.of("primary", "crystals", "exp", "vault");

    private BankCurrencies() {}

    public static boolean isHeld(String id) {
        Objects.requireNonNull(id, "id");
        return ID.matcher(id).matches() && !RESERVED.contains(id);
    }

    public static boolean isPrimary(String currency) {
        Objects.requireNonNull(currency, "currency");
        return currency.equalsIgnoreCase(PRIMARY_MONEY) || currency.equalsIgnoreCase(PRIMARY_COLUMN);
    }

    public static String columnOf(String currency) {
        return isPrimary(currency) ? PRIMARY_COLUMN : currency.toLowerCase(Locale.ROOT);
    }

    public static int scaleOf(String currency) {
        return isPrimary(currency) ? PRIMARY_SCALE : 0;
    }
}
