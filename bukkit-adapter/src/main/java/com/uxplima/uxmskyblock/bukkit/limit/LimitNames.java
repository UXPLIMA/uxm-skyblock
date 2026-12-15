package com.uxplima.uxmskyblock.bukkit.limit;

import java.util.Locale;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.EntityType;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.core.domain.limit.LimitType;

public final class LimitNames {

    private LimitNames() {}

    public static Component of(Messages messages, Audience reader, LimitType type) {
        String id = type.name().toLowerCase(Locale.ROOT);
        String key = "limits.types." + id;
        if (messages.has(key)) {
            return messages.renderPlain(reader, key);
        }
        Material material = Material.getMaterial(type.name());
        if (material != null) {
            return Component.translatable(material.translationKey());
        }
        EntityType entity = Registry.ENTITY_TYPE.get(NamespacedKey.minecraft(id));
        if (entity != null) {
            return Component.translatable(entity.translationKey());
        }
        return Component.text(type.name());
    }
}
