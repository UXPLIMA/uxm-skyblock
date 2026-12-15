package com.uxplima.uxmskyblock.bukkit.effect;

import java.util.Map;
import java.util.Objects;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.uxmlib.condition.ItemStore;
import com.uxplima.uxmlib.condition.OperandResolver;
import com.uxplima.uxmlib.condition.Wallet;
import com.uxplima.uxmlib.condition.action.ActionContext;
import com.uxplima.uxmlib.condition.action.ActionCostException;
import com.uxplima.uxmlib.condition.action.ActionList;
import com.uxplima.uxmlib.condition.wallet.BridgedWallet;
import com.uxplima.uxmlib.condition.wallet.Economies;
import com.uxplima.uxmlib.content.Operands;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import org.jspecify.annotations.Nullable;

public final class InteractionEffectPlayer {

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(InteractionEffectPlayer.class.getName());

    private final @Nullable SchedulerPort schedulerPort;

    private final Wallet wallet = BridgedWallet.ofServer(Economies.vault(), System.getLogger("uxmSkyblock"));

    private final com.uxplima.uxmskyblock.bukkit.i18n.Messages messages;

    public InteractionEffectPlayer() {
        this(null);
    }

    public InteractionEffectPlayer(@Nullable SchedulerPort schedulerPort) {
        this(schedulerPort, com.uxplima.uxmskyblock.bukkit.i18n.Messages.bundled());
    }

    public InteractionEffectPlayer(
            @Nullable SchedulerPort schedulerPort, com.uxplima.uxmskyblock.bukkit.i18n.Messages messages) {
        this.schedulerPort = schedulerPort;
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
    }

    public void fire(InteractionEffects effects, String interaction, Player player) {
        fire(effects, interaction, player, Map.of());
    }

    public void fire(InteractionEffects effects, String interaction, Player player, Map<String, String> says) {
        Objects.requireNonNull(effects, "effects must not be null");
        Objects.requireNonNull(interaction, "interaction must not be null");
        Objects.requireNonNull(player, "player must not be null");
        Objects.requireNonNull(says, "says must not be null");

        ActionList list = effects.of(interaction);
        if (list.actions().isEmpty()) {
            return;
        }
        Map<String, String> named = new java.util.HashMap<>(says);
        named.putIfAbsent("player_name", player.getName());
        try {
            list.run(contextFor(player, named));
        } catch (ActionCostException unpaid) {
            LOGGER.fine(() -> "The " + interaction + " list asked " + player.getName()
                    + " for something they could not pay, so none of it ran: " + unpaid.getMessage());
        } catch (RuntimeException failed) {
            LOGGER.warning(() -> "The " + interaction + " list could not be carried out for " + player.getName() + ": "
                    + failed.getMessage());
        }
    }

    private ActionContext contextFor(Player player, Map<String, String> says) {
        Server server = player.getServer();
        SchedulerPort scheduler = this.schedulerPort;
        ActionContext.Builder builder = ActionContext.builder(resolver(says))
                .player(player)
                .broadcast(player)
                .itemStore(ItemStore.inventory())
                .wallet(wallet)
                .consoleSink(line -> {
                    Runnable dispatch = () -> server.dispatchCommand(server.getConsoleSender(), line);
                    if (scheduler != null) {
                        scheduler.onGlobal(dispatch);
                    } else {
                        dispatch.run();
                    }
                })
                .playerSink(line -> server.dispatchCommand(player, line))
                .words(key -> messages.raw(player, key))
                .style(line -> messages.paint(player, line))
                .perReader(
                        (reader, key) -> messages.raw(reader instanceof Player one ? one : player, key),
                        (reader, line) -> messages.paint(reader instanceof Player one ? one : player, line))
                .barShown((shownTo, shownBar) -> {});
        if (scheduler != null) {
            builder.later(scheduler::asyncAfter);
        }
        return builder.build();
    }

    static OperandResolver resolver(Map<String, String> says) {
        OperandResolver standard = Operands.standard();
        if (says.isEmpty()) {
            return standard;
        }
        Map<String, String> held = Map.copyOf(says);
        return OperandResolver.ofBiFunction((player, template) -> standard.resolve(player, fill(template, held)));
    }

    static String fill(String template, Map<String, String> says) {
        String filled = template;
        for (Map.Entry<String, String> said : says.entrySet()) {
            filled = filled.replace("%" + said.getKey() + "%", said.getValue());
        }
        return filled;
    }
}
