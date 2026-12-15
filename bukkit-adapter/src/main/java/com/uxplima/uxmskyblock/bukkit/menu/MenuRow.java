package com.uxplima.uxmskyblock.bukkit.menu;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmlib.menu.runtime.MenuContext;

public record MenuRow(Map<String, String> words, Object handle) {

    public MenuRow {
        words = Map.copyOf(Objects.requireNonNull(words, "words must not be null"));
        Objects.requireNonNull(handle, "handle must not be null");
    }

    public static Optional<MenuRow> of(MenuContext ctx) {
        Objects.requireNonNull(ctx, "ctx must not be null");
        return ctx.entry().filter(MenuRow.class::isInstance).map(MenuRow.class::cast);
    }

    public static <T> Optional<T> handle(MenuContext ctx, Class<T> type) {
        Objects.requireNonNull(type, "type must not be null");
        return of(ctx).map(MenuRow::handle).filter(type::isInstance).map(type::cast);
    }
}
