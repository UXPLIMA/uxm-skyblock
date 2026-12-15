package com.uxplima.uxmskyblock.bukkit.command;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class BankAmount {

    private static final Pattern WRITTEN = Pattern.compile("\\$?([0-9]+(?:\\.[0-9]+)?)([kmb]?)");

    private BankAmount() {}

    static OptionalLong parse(String text) {
        String compact = text.strip().toLowerCase(Locale.ROOT).replaceAll("(?<=[0-9])[,_ ](?=[0-9])", "");
        Matcher matcher = WRITTEN.matcher(compact);
        if (!matcher.matches()) {
            return OptionalLong.empty();
        }
        BigDecimal amount = new BigDecimal(matcher.group(1)).multiply(scale(matcher.group(2)));
        try {
            long whole = amount.longValueExact();
            return whole > 0 ? OptionalLong.of(whole) : OptionalLong.empty();
        } catch (ArithmeticException notWholeOrTooLarge) {
            return OptionalLong.empty();
        }
    }

    private static BigDecimal scale(String suffix) {
        return switch (suffix) {
            case "k" -> BigDecimal.valueOf(1_000L);
            case "m" -> BigDecimal.valueOf(1_000_000L);
            case "b" -> BigDecimal.valueOf(1_000_000_000L);
            default -> BigDecimal.ONE;
        };
    }
}
