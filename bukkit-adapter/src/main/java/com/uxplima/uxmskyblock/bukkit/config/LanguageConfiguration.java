package com.uxplima.uxmskyblock.bukkit.config;

import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.ConfigurationNode;

public record LanguageConfiguration(String defaultLanguage, boolean followClient, String force) {

    public static final String DEFAULT_LANGUAGE = "en";

    public LanguageConfiguration {
        Objects.requireNonNull(defaultLanguage, "defaultLanguage must not be null");
        if (defaultLanguage.isBlank()) {
            throw new IllegalArgumentException("language.default must not be blank");
        }
        defaultLanguage = defaultLanguage.trim().toLowerCase(Locale.ROOT);
        force = force == null ? "" : force.trim();
    }

    public static LanguageConfiguration defaults() {
        return new LanguageConfiguration(DEFAULT_LANGUAGE, true, "");
    }

    public static LanguageConfiguration load(@Nullable ConfigurationNode rootNode) {
        if (rootNode == null) {
            return defaults();
        }
        ConfigurationNode language = rootNode.node("language");
        String configured = language.node("default").getString(DEFAULT_LANGUAGE);
        boolean followClient = language.node("follow-client").getBoolean(true);
        if (configured == null || configured.isBlank()) {
            configured = DEFAULT_LANGUAGE;
        }
        return new LanguageConfiguration(
                configured, followClient, language.node("force").getString(""));
    }

    public com.uxplima.uxmlib.text.language.LanguageSettings settings() {
        return new com.uxplima.uxmlib.text.language.LanguageSettings(
                defaultLocale(), followClient, force.isBlank() ? null : Locale.forLanguageTag(force));
    }

    public Locale defaultLocale() {
        return Locale.of(defaultLanguage);
    }
}
