package com.uxplima.uxmskyblock.bukkit.i18n;

import java.util.Locale;
import java.util.Objects;
import java.util.function.DoubleFunction;

import org.jspecify.annotations.Nullable;

public final class MoneyText {

    public static final String ECONOMY = "economy";

    private static volatile DoubleFunction<String> written = MoneyText::plain;

    private MoneyText() {}

    public static String of(long minorUnits) {
        return written.apply(minorUnits / 100.0);
    }

    public static String ofUnits(long units) {
        return written.apply((double) units);
    }

    public static void use(DoubleFunction<String> writer) {
        written = Objects.requireNonNull(writer, "writer must not be null");
    }

    public static void reset() {
        written = MoneyText::plain;
    }

    public static DoubleFunction<String> writer(String format, @Nullable DoubleFunction<String> economy) {
        Objects.requireNonNull(format, "format must not be null");
        if (ECONOMY.equalsIgnoreCase(format.strip())) {
            if (economy == null) {
                return MoneyText::plain;
            }
            return amount -> {
                try {
                    String own = economy.apply(amount);
                    return own == null || own.isBlank() ? plain(amount) : own;
                } catch (RuntimeException e) {
                    return plain(amount);
                }
            };
        }
        return amount -> format.replace("<amount>", plain(amount));
    }

    static String plain(double units) {
        return String.format(Locale.ROOT, "%,.2f", units);
    }
}
