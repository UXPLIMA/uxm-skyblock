package com.uxplima.uxmskyblock.bukkit.command;

import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import io.papermc.paper.command.brigadier.CommandSourceStack;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.uxplima.uxmlib.command.Cmd;
import com.uxplima.uxmskyblock.bukkit.menu.IslandControlMenu;
import org.jspecify.annotations.Nullable;

public final class CommandWindows {

    private final Supplier<@Nullable IslandControlMenu> menu;
    private volatile Predicate<Player> roles = player -> false;

    CommandWindows(Supplier<@Nullable IslandControlMenu> menu) {
        this.menu = Objects.requireNonNull(menu, "menu must not be null");
    }

    static CommandWindows none() {
        return new CommandWindows(() -> null);
    }

    public void useRoles(Predicate<Player> opensRoles) {
        this.roles = Objects.requireNonNull(opensRoles, "opensRoles must not be null");
    }

    boolean open(Player player, String specId, Runnable chat) {
        IslandControlMenu control = menu.get();
        if (control == null || !control.hasWindow(specId)) {
            return false;
        }
        control.openWindow(player, specId, chat);
        return true;
    }

    int openOr(CommandContext<CommandSourceStack> ctx, String specId, Command<CommandSourceStack> chat)
            throws CommandSyntaxException {
        if (ctx.getSource().getSender() instanceof Player player && open(player, specId, () -> answer(chat, ctx))) {
            return Cmd.OK;
        }
        return chat.run(ctx);
    }

    private static void answer(Command<CommandSourceStack> chat, CommandContext<CommandSourceStack> ctx) {
        try {
            chat.run(ctx);
        } catch (CommandSyntaxException e) {
            ctx.getSource()
                    .getSender()
                    .sendMessage(net.kyori.adventure.text.Component.text(String.valueOf(e.getMessage())));
        }
    }

    boolean openRoles(Player player) {
        return roles.test(player);
    }
}
