package com.uxplima.uxmskyblock.bukkit.bootstrap;

import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.menu.SkyblockMenuEngine;

final class SkyblockMenuVerbs {

    private SkyblockMenuVerbs() {}

    static void register(SkyblockMenuEngine engine, Messages messages, java.util.function.UnaryOperator<String> typed) {
        engine.action("skyblock:teleport-home", ctx -> {
            ctx.player().closeInventory();
            ctx.player().performCommand(typed.apply("home"));
        });
        engine.action("skyblock:bank", ctx -> {
            ctx.player().closeInventory();
            messages.send(ctx.player(), "menu.control.bank_hint");
        });
        engine.action("skyblock:upgrades", ctx -> {
            ctx.player().closeInventory();
            ctx.player().performCommand(typed.apply("upgrades"));
        });
        engine.action("skyblock:members", ctx -> {
            ctx.player().closeInventory();
            ctx.player().performCommand(typed.apply("members"));
        });
        engine.action("skyblock:settings", ctx -> {
            ctx.player().closeInventory();
            ctx.player().performCommand(typed.apply("settings"));
        });
        engine.action("skyblock:invite", ctx -> {
            String name = ctx.arg().strip();
            ctx.player().closeInventory();
            if (name.isEmpty()) {
                messages.send(ctx.player(), "menu.control.members_hint");
                return;
            }
            ctx.player().performCommand(typed.apply("invite " + name));
        });
        engine.action("skyblock:shop", ctx -> {
            ctx.player().closeInventory();
            ctx.player().performCommand(typed.apply("shop"));
        });
        engine.action("skyblock:island", ctx -> {
            String line = ctx.arg().strip();
            if (!line.isEmpty()) {
                ctx.player().performCommand(typed.apply(line));
            }
        });
        engine.action("skyblock:buy-upgrade", ctx -> {
            String upgradeKey = ctx.arg().strip();
            if (upgradeKey.isEmpty()) {
                messages.send(ctx.player(), "menu.control.upgrade_unnamed");
                return;
            }
            ctx.player().performCommand(typed.apply("upgrades buy " + upgradeKey));
        });
    }
}
