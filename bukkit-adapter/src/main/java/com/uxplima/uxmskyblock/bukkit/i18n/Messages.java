package com.uxplima.uxmskyblock.bukkit.i18n;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.style.Styler;
import com.uxplima.uxmlib.text.style.Theme;
import com.uxplima.uxmskyblock.bukkit.config.LanguageConfiguration;
import org.jspecify.annotations.Nullable;

public final class Messages {

    private final MessageProvider provider;
    private final LocaleSource locales;
    private final @org.jspecify.annotations.Nullable PlayerLanguage players;

    public Messages(MessageProvider provider, LocaleSource locales) {
        this(provider, locales, ThemeSource.shippedInOrdinaryLetters());
    }

    public Messages(MessageProvider provider, LocaleSource locales, Theme theme) {
        this(provider, locales, theme, null);
    }

    public Messages(
            MessageProvider provider,
            LocaleSource locales,
            Theme theme,
            @org.jspecify.annotations.Nullable PlayerLanguage players) {
        this.players = players;
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
        this.locales = Objects.requireNonNull(locales, "locales must not be null");
        provider.useStyler(new Styler(Objects.requireNonNull(theme, "theme must not be null")));
    }

    public static Messages of(MessageProvider provider, LanguageConfiguration language) {
        return of(provider, language, ThemeSource.shippedInOrdinaryLetters());
    }

    public static Messages of(MessageProvider provider, LanguageConfiguration language, Theme theme) {
        Objects.requireNonNull(language, "language must not be null");
        LocaleSource source = language.followClient()
                ? LocaleSource.ofDefault(language.defaultLocale())
                : new ServerLocaleSource(language.defaultLocale());
        return new Messages(provider, source, theme);
    }

    public static Messages bundled() {
        MessageProvider provider = new MessageProvider(LanguageConfiguration.DEFAULT_LANGUAGE);
        provider.loadBundledDefaults(Messages.class.getClassLoader());
        return of(provider, LanguageConfiguration.defaults(), ThemeSource.shippedInOrdinaryLetters());
    }

    public Component render(Audience viewer, String key, TagResolver... resolvers) {
        return provider.getComponent(key, languageOf(viewer), resolvers);
    }

    public Component renderPlain(Audience viewer, String key, TagResolver... resolvers) {
        return provider.getComponentWithoutPrefix(key, languageOf(viewer), resolvers);
    }

    public @Nullable String raw(Audience viewer, String key) {
        if (!has(key)) {
            return null;
        }
        String language = languageOf(viewer);
        return provider.style(provider.getRaw(key, language), language);
    }

    public String paint(Audience viewer, String line) {
        Objects.requireNonNull(line, "line must not be null");
        return provider.styler().tokens(line, Locale.forLanguageTag(languageOf(viewer)));
    }

    public String words(Audience viewer, String written) {
        Objects.requireNonNull(written, "written must not be null");
        if (!written.startsWith("@")) {
            return written;
        }
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(renderPlain(viewer, written.substring(1)));
    }

    public String named(Audience viewer, String group, String id, String written) {
        String key = group + "." + id.toLowerCase(Locale.ROOT);
        return has(key) ? words(viewer, "@" + key) : written;
    }

    public String stored(String group, String id, String written) {
        String key = group + "." + id.toLowerCase(Locale.ROOT);
        return has(key) ? "@" + key : written;
    }

    public void send(Audience viewer, String key, TagResolver... resolvers) {
        Objects.requireNonNull(viewer, "viewer must not be null");
        viewer.sendMessage(render(viewer, key, resolvers));
    }

    public void sendPlain(Audience viewer, String key, TagResolver... resolvers) {
        Objects.requireNonNull(viewer, "viewer must not be null");
        viewer.sendMessage(renderPlain(viewer, key, resolvers));
    }

    public List<Component> renderAll(Audience viewer, String key, TagResolver... resolvers) {
        String language = languageOf(viewer);
        List<String> templates = provider.getRawList(key, language);
        List<Component> rendered = new ArrayList<>(templates.size());
        for (String template : templates) {
            rendered.add(provider.renderCatalogued(template, language, resolvers));
        }
        return List.copyOf(rendered);
    }

    public void sendAll(Audience viewer, String key, TagResolver... resolvers) {
        Objects.requireNonNull(viewer, "viewer must not be null");
        for (Component line : renderAll(viewer, key, resolvers)) {
            viewer.sendMessage(line);
        }
    }

    public boolean has(String key) {
        Objects.requireNonNull(key, "key must not be null");
        return provider.getKeys(provider.defaultLocale()).contains(key);
    }

    public Styler styler() {
        return provider.styler();
    }

    public java.util.Optional<PlayerLanguage> players() {
        return java.util.Optional.ofNullable(players);
    }

    public LocaleSource locales() {
        return locales;
    }

    public MessageProvider provider() {
        return provider;
    }

    private String languageOf(Audience viewer) {
        Objects.requireNonNull(viewer, "viewer must not be null");
        Locale locale = locales.localeOf(viewer);
        if (locale == null) {
            return provider.defaultLocale();
        }
        return locale.getLanguage().toLowerCase(Locale.ROOT);
    }
}
