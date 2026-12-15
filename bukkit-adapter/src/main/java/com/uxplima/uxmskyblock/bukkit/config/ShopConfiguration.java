package com.uxplima.uxmskyblock.bukkit.config;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.domain.shop.PricingCurve;
import org.spongepowered.configurate.ConfigurationNode;

public record ShopConfiguration(
        boolean enabled,
        double dampingFactor,
        long defaultStockBaseline,
        double defaultElasticity,
        Map<String, PricingCurve> items) {

    private static final Logger LOGGER = Logger.getLogger(ShopConfiguration.class.getName());

    public static final boolean DEFAULT_ENABLED = true;
    public static final double DEFAULT_DAMPING_FACTOR = 0.85;
    public static final long DEFAULT_STOCK_BASELINE = 100L;
    public static final double DEFAULT_ELASTICITY = 0.5;

    public ShopConfiguration {
        items = items == null ? Map.of() : Map.copyOf(items);
        if (dampingFactor <= 0.0 || dampingFactor > 1.0) {
            throw new IllegalArgumentException("dampingFactor must be in range (0.0, 1.0]: " + dampingFactor);
        }
        if (defaultStockBaseline <= 0) {
            throw new IllegalArgumentException("defaultStockBaseline must be positive: " + defaultStockBaseline);
        }
        if (defaultElasticity <= 0.0) {
            throw new IllegalArgumentException("defaultElasticity must be positive: " + defaultElasticity);
        }
    }

    public static ShopConfiguration defaultConfiguration() {
        return new ShopConfiguration(
                DEFAULT_ENABLED, DEFAULT_DAMPING_FACTOR, DEFAULT_STOCK_BASELINE, DEFAULT_ELASTICITY, Map.of());
    }

    public static ShopConfiguration load(ConfigurationNode rootNode) {
        Objects.requireNonNull(rootNode, "rootNode must not be null");
        ConfigurationNode node = rootNode.node("shop");
        if (node.virtual() || node.empty()) {
            return defaultConfiguration();
        }

        boolean enabled = node.node("enabled").getBoolean(DEFAULT_ENABLED);
        double damping = node.node("damping-factor").getDouble(DEFAULT_DAMPING_FACTOR);

        long stockBaseline = node.node("default-stock-baseline").getLong(DEFAULT_STOCK_BASELINE);
        double elasticity = node.node("default-elasticity").getDouble(DEFAULT_ELASTICITY);

        Map<String, PricingCurve> items = readItems(node.node("items"), stockBaseline, elasticity);

        return new ShopConfiguration(enabled, damping, stockBaseline, elasticity, items);
    }

    private static Map<String, PricingCurve> readItems(
            ConfigurationNode itemsNode, long defaultStockBaseline, double defaultElasticity) {
        if (itemsNode.virtual() || !itemsNode.isMap()) {
            return Map.of();
        }
        Map<String, PricingCurve> items = new LinkedHashMap<>();
        for (var entry : itemsNode.childrenMap().entrySet()) {
            String key = String.valueOf(entry.getKey()).trim().toUpperCase(java.util.Locale.ROOT);
            if (key.isEmpty()) {
                continue;
            }
            ConfigurationNode item = entry.getValue();
            long base = item.node("base-price").getLong(0L);
            if (base <= 0) {
                LOGGER.log(Level.WARNING, "Shop item {0} names no positive base-price and is not sold.", key);
                continue;
            }
            long floor = item.node("floor-price").getLong(Math.max(1L, base / 2));
            long ceiling = item.node("ceiling-price").getLong(base * 2);
            double elasticity = item.node("elasticity").getDouble(defaultElasticity);
            long baseline = item.node("stock-baseline").getLong(defaultStockBaseline);
            try {
                items.put(key, new PricingCurve(base, floor, ceiling, elasticity, baseline));
            } catch (IllegalArgumentException wrong) {
                LOGGER.log(
                        Level.WARNING,
                        "Shop item {0} is not sold, because its prices do not make a curve: {1}",
                        new Object[] {key, wrong.getMessage()});
            }
        }
        return Map.copyOf(items);
    }
}
