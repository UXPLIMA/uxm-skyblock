package com.uxplima.uxmskyblock.bukkit.vault;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.uxplima.uxmskyblock.bukkit.config.VaultConfiguration;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.inventory.BukkitInventorySerializer;
import com.uxplima.uxmskyblock.bukkit.menu.SkyblockMenuEngine;
import com.uxplima.uxmskyblock.bukkit.session.ActiveSession;
import com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.application.vault.IslandVaultService;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandMember;
import com.uxplima.uxmskyblock.core.domain.island.IslandPermission;
import com.uxplima.uxmskyblock.core.domain.island.IslandRole;
import com.uxplima.uxmskyblock.core.domain.vault.VaultPageBusyException;
import com.uxplima.uxmskyblock.core.domain.vault.VaultPageLimitExceededException;
import com.uxplima.uxmskyblock.core.domain.vault.VaultPermissionDeniedException;
import org.jspecify.annotations.Nullable;

public final class IslandVaultWindow {

    private final VaultPages drawer = new VaultPages(this);

    private final VaultLog log = new VaultLog(this);

    final VaultCommits commits = new VaultCommits(this);

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(IslandVaultWindow.class.getName());

    static final java.time.format.DateTimeFormatter WHEN = java.time.format.DateTimeFormatter.ofPattern(
                    "yyyy-MM-dd HH:mm", Locale.ROOT)
            .withZone(java.time.ZoneId.systemDefault());

    public record VaultHolder(
            IslandId islandId,
            int page,
            ProfileId profileId,
            String sessionId,
            List<ItemStack> openedWith,
            boolean mayDeposit,
            boolean mayWithdraw,
            List<Integer> pageSlots,
            List<ItemStack> beyond,
            java.util.concurrent.atomic.AtomicBoolean written)
            implements InventoryHolder, com.uxplima.uxmskyblock.bukkit.session.WritesPlayerStateItself {

        public VaultHolder {
            Objects.requireNonNull(islandId, "islandId must not be null");
            Objects.requireNonNull(profileId, "profileId must not be null");
            Objects.requireNonNull(sessionId, "sessionId must not be null");
            Objects.requireNonNull(openedWith, "openedWith must not be null");
            Objects.requireNonNull(pageSlots, "pageSlots must not be null");
            Objects.requireNonNull(beyond, "beyond must not be null");
            Objects.requireNonNull(written, "written must not be null");
            openedWith = List.copyOf(openedWith);
            pageSlots = List.copyOf(pageSlots);
            beyond = List.copyOf(beyond);
            if (pageSlots.size() != openedWith.size()) {
                throw new IllegalArgumentException(
                        "the window shows " + pageSlots.size() + " slots of a page of " + openedWith.size());
            }
        }

        public VaultHolder(
                IslandId islandId,
                int page,
                ProfileId profileId,
                String sessionId,
                List<ItemStack> openedWith,
                boolean mayDeposit,
                boolean mayWithdraw) {
            this(
                    islandId,
                    page,
                    profileId,
                    sessionId,
                    openedWith,
                    mayDeposit,
                    mayWithdraw,
                    java.util.stream.IntStream.range(0, openedWith.size())
                            .boxed()
                            .toList(),
                    List.of(),
                    new java.util.concurrent.atomic.AtomicBoolean());
        }

        public static Optional<VaultHolder> of(@Nullable Inventory window) {
            if (window == null) {
                return Optional.empty();
            }
            InventoryHolder holder = window.getHolder();
            if (holder instanceof VaultHolder vault) {
                return Optional.of(vault);
            }
            if (holder instanceof com.uxplima.uxmlib.menu.runtime.MenuHolder menu
                    && menu.ctx().subjectRaw().orElse(null) instanceof VaultHolder vault) {
                return Optional.of(vault);
            }
            return Optional.empty();
        }

        public @Nullable ItemStack[] pageOf(Inventory window) {
            @Nullable ItemStack[] shown = new ItemStack[pageSlots.size()];
            for (int index = 0; index < pageSlots.size(); index++) {
                int slot = pageSlots.get(index);
                shown[index] = slot < window.getSize() ? window.getItem(slot) : null;
            }
            return shown;
        }

        public @Nullable ItemStack[] stored(@Nullable ItemStack[] shown) {
            @Nullable ItemStack[] stored = java.util.Arrays.copyOf(shown, shown.length + beyond.size());
            for (int index = 0; index < beyond.size(); index++) {
                ItemStack kept = beyond.get(index);
                stored[shown.length + index] = kept.getType().isAir() ? null : kept.clone();
            }
            return stored;
        }

        boolean takeTheWrite() {
            return written.compareAndSet(false, true);
        }

        @Override
        public Inventory getInventory() {
            throw new UnsupportedOperationException("The holder is a marker; the inventory owns it, not the reverse.");
        }

        @Override
        public ItemStack @Nullable [] inventoryAsStored(Player player, Inventory window) {
            return WhatThePageOwes.asStored(
                    player.getInventory().getContents(),
                    player.getItemOnCursor(),
                    WhatThePageOwes.between(openedWith, pageOf(window)));
        }
    }

    public static final String FILE = "island-vault-page";

    public static final String PAGE = "skyblock:vault-page";

    public static final String TURN = "skyblock:vault-open";

    final IslandVaultService vaultService;
    final IslandStoragePort islandStoragePort;
    final SchedulerPort schedulerPort;
    final VaultConfiguration configuration;
    final Messages messages;
    private final @Nullable PlayerSessionCoordinator sessionCoordinator;

    @Nullable SkyblockMenuEngine engine;

    private final java.util.concurrent.atomic.AtomicBoolean saidTheFileCannotHoldAPage =
            new java.util.concurrent.atomic.AtomicBoolean();

    public IslandVaultWindow(
            IslandVaultService vaultService,
            IslandStoragePort islandStoragePort,
            SchedulerPort schedulerPort,
            VaultConfiguration configuration,
            Messages messages,
            @Nullable PlayerSessionCoordinator sessionCoordinator) {
        this.vaultService = Objects.requireNonNull(vaultService, "vaultService must not be null");
        this.islandStoragePort = Objects.requireNonNull(islandStoragePort, "islandStoragePort must not be null");
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.configuration = Objects.requireNonNull(configuration, "configuration must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.sessionCoordinator = sessionCoordinator;
    }

    public void useMenuEngine(SkyblockMenuEngine engine) {
        this.engine = Objects.requireNonNull(engine, "engine must not be null");
        engine.bindings().content(PAGE, new VaultPageContent(this));
        engine.action(TURN, ctx -> {
            try {
                int page = Integer.parseInt(ctx.arg().strip());
                ctx.player().closeInventory();
                open(ctx.player(), page);
            } catch (NumberFormatException notAPage) {
                LOGGER.warning(() -> FILE + ": " + TURN + " names no page: " + ctx.arg());
            }
        });
    }

    public void open(Player player, int page) {
        Objects.requireNonNull(player, "player must not be null");
        if (com.uxplima.uxmskyblock.bukkit.creative.SealedInventory.holds(player)) {
            messages.send(player, "sealed.refused");
            return;
        }
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());
        Optional<ProfileId> optProfile = activeProfile(player);
        if (optProfile.isEmpty()) {
            messages.send(player, "error.session_not_active");
            return;
        }
        ProfileId profileId = optProfile.get();

        schedulerPort.async(() -> {
            Optional<IslandId> optIslandId = islandStoragePort.findIslandIdByProfileId(profileId);
            if (optIslandId.isEmpty()) {
                schedulerPort.onEntity(playerUuid, () -> messages.send(player, "error.no_island"));
                return;
            }
            Optional<Island> optIsland = islandStoragePort.findIslandById(optIslandId.get());
            if (optIsland.isEmpty()) {
                schedulerPort.onEntity(playerUuid, () -> messages.send(player, "error.no_island"));
                return;
            }
            Island island = optIsland.get();
            IslandRole role = roleOf(island, profileId);

            try {
                IslandVaultService.VaultOpenResult opened = vaultService.openVaultPage(
                        island, profileId, role, page, player.getUniqueId(), configuration.leaseDuration());
                boolean mayDeposit = role.hasPermission(IslandPermission.VAULT_DEPOSIT);
                boolean mayWithdraw = role.hasPermission(IslandPermission.VAULT_WITHDRAW);
                int pages = vaultService.getMaxAllowedPages(island.id());
                schedulerPort.onEntity(
                        playerUuid,
                        () -> drawer.show(
                                player,
                                island.id(),
                                new Opened(page, pages, opened),
                                profileId,
                                mayDeposit,
                                mayWithdraw));
            } catch (VaultPermissionDeniedException denied) {
                schedulerPort.onEntity(playerUuid, () -> messages.send(player, "vault.no_permission"));
            } catch (VaultPageLimitExceededException limit) {
                schedulerPort.onEntity(
                        playerUuid,
                        () -> messages.send(
                                player,
                                "vault.page_out_of_range",
                                Placeholder.unparsed("page", Integer.toString(page)),
                                Placeholder.unparsed("max", Integer.toString(limit.maxAllowedPages()))));
            } catch (VaultPageBusyException busy) {
                schedulerPort.onEntity(
                        playerUuid,
                        () -> messages.send(
                                player, "vault.busy", Placeholder.unparsed("page", Integer.toString(page))));
            }
        });
    }

    static String nameOf(Island island, String actorProfileId) {
        for (IslandMember member : island.members().values()) {
            if (member.profileId().toString().equals(actorProfileId)) {
                String name =
                        Bukkit.getOfflinePlayer(member.playerUuid().value()).getName();
                return name != null ? name : actorProfileId;
            }
        }
        return actorProfileId;
    }

    record Opened(int page, int pages, IslandVaultService.VaultOpenResult result) {}

    @Nullable List<Integer> pageSlotsOf(SkyblockMenuEngine files) {
        Optional<com.uxplima.uxmlib.menu.spec.MenuSpec> spec = files.spec(FILE);
        if (spec.isEmpty()) {
            return null;
        }
        com.uxplima.uxmlib.menu.spec.ContentRegionSpec region =
                spec.get().contents().get(PAGE);
        int size = configuration.slotsPerPage();
        if (region == null || region.slots().slots().size() != size) {
            if (saidTheFileCannotHoldAPage.compareAndSet(false, true)) {
                LOGGER.warning(() -> "menus/" + FILE + ".conf needs a content region \"" + PAGE + "\" of " + size
                        + " slots, as many as slots-per-page in modules/vault.conf. The vault opens in the"
                        + " window built in code until it has one.");
            }
            return null;
        }
        return region.slots().slots();
    }

    static java.util.Map<String, String> valuesOf(VaultHolder holder, int pages) {
        String access;
        if (holder.mayDeposit() && holder.mayWithdraw()) {
            access = "<key:menu.vault_page.access_both>";
        } else if (holder.mayWithdraw()) {
            access = "<key:menu.vault_page.access_take>";
        } else if (holder.mayDeposit()) {
            access = "<key:menu.vault_page.access_put>";
        } else {
            access = "<key:menu.vault_page.access_look>";
        }
        return java.util.Map.of(
                "page", Integer.toString(holder.page()),
                "pages", Integer.toString(pages),
                "previous_page", Integer.toString(holder.page() - 1),
                "next_page", Integer.toString(holder.page() + 1),
                "pages_after", Integer.toString(Math.max(0, pages - holder.page())),
                "access", access);
    }

    public void sayTheRoleRefused(Player player, boolean takingOut) {
        messages.send(player, takingOut ? "vault.no_withdraw" : "vault.no_deposit");
    }

    static void landed(@Nullable PlayerAtClose playerState) {
        if (playerState != null) {
            playerState.session().selfWriteLanded();
        }
    }

    record PlayerAtClose(
            ActiveSession session,
            com.uxplima.uxmskyblock.core.domain.session.ServerNodeId node,
            com.uxplima.uxmskyblock.core.domain.inventory.ProfileInventoryRecord state) {}

    @Nullable PlayerAtClose stateOf(Player player, VaultHolder holder) {
        PlayerSessionCoordinator sessions = this.sessionCoordinator;
        if (sessions == null) {
            return null;
        }
        ActiveSession session = sessions.getActiveSession(player.getUniqueId());
        if (session == null || !session.activeProfileId().equals(holder.profileId())) {
            return null;
        }
        return new PlayerAtClose(
                session,
                sessions.nodeId(),
                BukkitInventorySerializer.snapshotPlayer(
                        player, session.activeProfileId(), session.lastDurableVersion()));
    }

    IslandRole roleOf(Island island, ProfileId profileId) {
        IslandMember member = island.members().get(profileId);
        return member != null ? member.role() : IslandRole.VISITOR;
    }

    Optional<ProfileId> activeProfile(Player player) {
        if (sessionCoordinator == null) {
            return Optional.empty();
        }
        return sessionCoordinator.activeProfile(player.getUniqueId());
    }

    public void commit(Player player, VaultHolder holder, ItemStack[] contents) {
        commits.commit(player, holder, contents);
    }

    public void writeBeforeStop(Player player) {
        commits.writeBeforeStop(player);
    }

    void closeBeforeTheLeaseRunsOut(Player player, VaultHolder holder) {
        commits.closeBeforeTheLeaseRunsOut(player, holder);
    }

    public void showLog(Player player, int limit) {
        log.showLog(player, limit);
    }
}
