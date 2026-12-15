package com.uxplima.uxmskyblock.bukkit.i18n;

import java.util.Locale;
import java.util.Objects;

import net.kyori.adventure.audience.Audience;

import com.uxplima.uxmlib.text.message.LocaleSource;

public record ServerLocaleSource(Locale defaultLocale) implements LocaleSource {

    public ServerLocaleSource {
        Objects.requireNonNull(defaultLocale, "defaultLocale must not be null");
    }

    @Override
    public Locale localeOf(Audience viewer) {
        Objects.requireNonNull(viewer, "viewer must not be null");
        return defaultLocale;
    }
}
