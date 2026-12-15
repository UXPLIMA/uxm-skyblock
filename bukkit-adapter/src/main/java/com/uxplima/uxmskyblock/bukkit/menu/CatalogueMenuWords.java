package com.uxplima.uxmskyblock.bukkit.menu;

import java.util.Map;
import java.util.Objects;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.ArgumentQueue;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.uxplima.uxmlib.gui.GuiText;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;

public final class CatalogueMenuWords implements GuiText {

    private final Messages messages;
    private final SkyblockTiles tiles;

    public CatalogueMenuWords(Messages messages) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.tiles = new SkyblockTiles(messages);
    }

    @Override
    public Component text(Player viewer, String key, Map<String, String> placeholders) {
        Objects.requireNonNull(viewer, "viewer must not be null");
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(placeholders, "placeholders must not be null");
        return messages.renderPlain(viewer, key, resolvers(viewer, placeholders));
    }

    @Override
    public Component render(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        return messages.provider().renderTemplate(raw);
    }

    @Override
    public Component renderFor(Player viewer, String raw, Map<String, String> placeholders) {
        Objects.requireNonNull(raw, "raw must not be null");
        Objects.requireNonNull(placeholders, "placeholders must not be null");
        if (SkyblockTiles.marks(raw)) {
            return tiles.lore(viewer, raw, resolvers(viewer, placeholders));
        }
        return messages.provider().renderTemplate(raw, resolvers(viewer, placeholders));
    }

    @Override
    public Component textUnprefixed(Player viewer, String key, Map<String, String> placeholders) {
        return text(viewer, key, placeholders);
    }

    private TagResolver[] resolvers(Player viewer, Map<String, String> placeholders) {
        TagResolver[] spelled = placeholders.entrySet().stream()
                .map(entry -> (TagResolver) Placeholder.unparsed(entry.getKey(), entry.getValue()))
                .toArray(TagResolver[]::new);
        TagResolver[] all = java.util.Arrays.copyOf(spelled, spelled.length + 1);
        all[spelled.length] = new ArgumentTags(messages, viewer, placeholders);
        return all;
    }

    private record ArgumentTags(Messages messages, Player viewer, Map<String, String> placeholders)
            implements TagResolver {

        private static final String PREFIX = "argument_";

        private static final java.util.regex.Pattern TRANSLATED =
                java.util.regex.Pattern.compile("<lang:([a-z0-9_.-]+)>");

        private static final java.util.regex.Pattern CATALOGUED =
                java.util.regex.Pattern.compile("(?:<key:[a-z0-9_.-]+>)+");

        private static final java.util.regex.Pattern CATALOGUE_KEY =
                java.util.regex.Pattern.compile("<key:([a-z0-9_.-]+)>");

        private static final String ENTRY = "entry_";

        @Override
        public @org.jspecify.annotations.Nullable Tag resolve(
                String name, ArgumentQueue arguments, net.kyori.adventure.text.minimessage.Context ctx) {
            String value = valueOf(name);
            if (value == null) {
                return null;
            }
            java.util.regex.Matcher translated = TRANSLATED.matcher(value);
            if (translated.matches()) {
                return Tag.selfClosingInserting(Component.translatable(translated.group(1)));
            }
            if (CATALOGUED.matcher(value).matches()) {
                net.kyori.adventure.text.TextComponent.Builder lines = Component.text();
                java.util.regex.Matcher key = CATALOGUE_KEY.matcher(value);
                while (key.find()) {
                    lines.append(messages.renderPlain(viewer, key.group(1), this));
                }
                return Tag.selfClosingInserting(lines.build());
            }
            return Tag.selfClosingInserting(Component.text(value));
        }

        @Override
        public boolean has(String name) {
            return valueOf(name) != null;
        }

        private @org.jspecify.annotations.Nullable String valueOf(String name) {
            return name.startsWith(PREFIX) || name.startsWith(ENTRY) ? placeholders.get(name) : null;
        }
    }
}
