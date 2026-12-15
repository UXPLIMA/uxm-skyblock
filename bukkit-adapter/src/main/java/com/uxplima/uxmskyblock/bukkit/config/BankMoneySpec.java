package com.uxplima.uxmskyblock.bukkit.config;

import java.util.List;
import java.util.Objects;

import com.uxplima.uxmskyblock.bukkit.i18n.MoneyText;
import org.spongepowered.configurate.ConfigurationNode;

public record BankMoneySpec(String displayName, String icon, int order, List<Long> quick, String format) {

    public static final BankMoneySpec DEFAULT =
            new BankMoneySpec("@bank.currencies.money", "GOLD_INGOT", 0, List.of(100L, 1000L), MoneyText.ECONOMY);

    public BankMoneySpec {
        Objects.requireNonNull(displayName, "displayName must not be null");
        Objects.requireNonNull(icon, "icon must not be null");
        quick = List.copyOf(Objects.requireNonNull(quick, "quick must not be null"));
        Objects.requireNonNull(format, "format must not be null");
        if (format.isBlank()) {
            format = MoneyText.ECONOMY;
        }
    }

    public BankMoneySpec(String displayName, String icon, int order, List<Long> quick) {
        this(displayName, icon, order, quick, MoneyText.ECONOMY);
    }

    public static BankMoneySpec load(ConfigurationNode root) {
        ConfigurationNode node =
                Objects.requireNonNull(root, "root must not be null").node("bank", "money");
        return new BankMoneySpec(
                node.node("display-name").getString(DEFAULT.displayName()),
                node.node("icon").getString(DEFAULT.icon()),
                node.node("order").getInt(DEFAULT.order()),
                BankCurrencySpec.quickOf(node.node("quick"), DEFAULT.quick()),
                node.node("format").getString(DEFAULT.format()));
    }
}
