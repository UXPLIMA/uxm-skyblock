package com.uxplima.uxmskyblock.bukkit.bedrock;

import java.util.Objects;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class FormText {

    private FormText() {}

    public static String of(Component line) {
        return PlainTextComponentSerializer.plainText()
                .serialize(Objects.requireNonNull(line, "line must not be null"));
    }
}
