package com.uxplima.uxmskyblock.bukkit.i18n;

import java.util.Objects;

import org.bukkit.Material;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

public final class ItemNames {

    private ItemNames() {}

    public static Component of(String itemKey) {
        Objects.requireNonNull(itemKey, "itemKey");
        Material material = Material.matchMaterial(itemKey);
        return material == null ? Component.text(itemKey) : Component.translatable(material.translationKey());
    }

    public static String word(String itemKey) {
        Objects.requireNonNull(itemKey, "itemKey must not be null");
        Material material = Material.matchMaterial(itemKey);
        return material == null ? itemKey : "<lang:" + material.translationKey() + ">";
    }

    public static TagResolver placeholder(String tag, String itemKey) {
        return Placeholder.component(tag, of(itemKey));
    }
}
