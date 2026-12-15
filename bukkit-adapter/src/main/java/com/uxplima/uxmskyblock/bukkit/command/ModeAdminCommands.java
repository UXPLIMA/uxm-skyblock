package com.uxplima.uxmskyblock.bukkit.command;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

import org.bukkit.plugin.java.JavaPlugin;

import io.papermc.paper.command.brigadier.CommandSourceStack;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.uxplima.uxmlib.command.Cmd;
import com.uxplima.uxmlib.command.CommandRegistrar;
import com.uxplima.uxmlib.command.Gate;
import com.uxplima.uxmlib.command.annotation.ConfiguredCommands;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator;
import com.uxplima.uxmskyblock.core.application.island.IslandLocationService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import org.jspecify.annotations.Nullable;

public final class ModeAdminCommands {

    static final String ROOT = "isadmin";

    public interface Mode {

        String key();

        LiteralArgumentBuilder<CommandSourceStack> build(ModeAdminCommands admin);
    }

    private final List<Mode> modes;
    private final IslandLocationService locations;
    private final @Nullable PlayerSessionCoordinator sessions;
    private final SchedulerPort scheduler;
    private final Messages messages;

    public ModeAdminCommands(
            List<Mode> modes,
            IslandLocationService locations,
            @Nullable PlayerSessionCoordinator sessions,
            SchedulerPort scheduler,
            Messages messages) {
        this.modes = List.copyOf(modes);
        this.locations = Objects.requireNonNull(locations, "locations must not be null");
        this.sessions = sessions;
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
    }

    public static LiteralArgumentBuilder<CommandSourceStack> verb(
            String verb, com.uxplima.uxmskyblock.bukkit.permission.CatalogPermissions permission) {
        return Cmd.literal(verb).requires(Gate.permission(permission.node()));
    }

    public Optional<LiteralArgumentBuilder<CommandSourceStack>> build(
            @Nullable ConfiguredCommands names, BiPredicate<org.bukkit.command.CommandSender, String> reads) {
        ConfiguredCommandTree tree = new ConfiguredCommandTree(names, reads, ROOT, ROOT, List.of());
        if (modes.isEmpty() || !tree.root().enabled()) {
            return Optional.empty();
        }
        LiteralArgumentBuilder<CommandSourceStack> root = Cmd.literal(ROOT);
        Gate anyBranch = null;
        for (Mode mode : modes) {
            LiteralArgumentBuilder<CommandSourceStack> branch = mode.build(this);
            Gate anyVerb = branch.getArguments().stream()
                    .map(verb -> Gate.of(verb.getRequirement()))
                    .reduce(Gate::or)
                    .orElseGet(Gate::open);
            anyBranch = anyBranch == null ? anyVerb : anyBranch.or(anyVerb);
            ConfiguredCommandTree named = new ConfiguredCommandTree(
                    names, reads, ConfiguredCommands.branchKey(ROOT, mode.key()), mode.key(), List.of());
            root.then(named.applyToBranches(branch.requires(anyVerb)));
        }
        root.requires(anyBranch == null ? Gate.open() : anyBranch);
        return Optional.of(tree.apply(root));
    }

    public void register(
            JavaPlugin plugin,
            @Nullable ConfiguredCommands names,
            BiPredicate<org.bukkit.command.CommandSender, String> reads) {
        build(names, reads).ifPresent(root -> {
            ConfiguredCommandTree tree = new ConfiguredCommandTree(names, reads, ROOT, ROOT, List.of());
            CommandRegistrar.register(
                    plugin,
                    root.build(),
                    "What an operator does to a mode's islands",
                    tree.rootAliases(),
                    (source, gate) -> send(source.getSender(), "command.no_permission"));
        });
    }

    public void island(CommandSourceStack source, String target, Consumer<IslandId> then) {
        scheduler.async(() -> {
            Optional<IslandId> found = IslandAdminCommands.resolveIslandId(sessions, locations, target);
            if (found.isEmpty()) {
                send(source.getSender(), "admin.island_unresolved", Placeholder.unparsed("target", target));
                return;
            }
            then.accept(found.get());
        });
    }

    public IslandLocationService locations() {
        return locations;
    }

    public SchedulerPort scheduler() {
        return scheduler;
    }

    public Messages messages() {
        return messages;
    }

    public void send(Audience audience, String key, TagResolver... resolvers) {
        messages.send(audience, key, resolvers);
    }
}
