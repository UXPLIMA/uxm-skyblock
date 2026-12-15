package com.uxplima.uxmskyblock.bukkit.tradewinds;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.uxplima.uxmskyblock.bukkit.i18n.Messages;

final class Names {

    private Names() {}

    static TagResolver of(
            Messages messages, net.kyori.adventure.audience.Audience player, String tag, String group, String id) {
        String key = "tradewinds." + group + "." + id;
        return messages.raw(player, key) == null
                ? Placeholder.unparsed(tag, id)
                : Placeholder.component(tag, messages.renderPlain(player, key));
    }

    static String plain(Messages messages, Player player, String group, String id) {
        String key = "tradewinds." + group + "." + id;
        return messages.raw(player, key) == null
                ? id
                : net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                        .serialize(messages.renderPlain(player, key));
    }
}
