package com.uxplima.uxmskyblock.bukkit.oneblock;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer;
import com.uxplima.uxmskyblock.bukkit.effect.InteractionEffects;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.listener.IslandProtectionListener;
import com.uxplima.uxmskyblock.bukkit.mission.ModeMissions;
import com.uxplima.uxmskyblock.core.application.oneblock.OneBlockProgressPort;
import com.uxplima.uxmskyblock.core.application.oneblock.OneBlockService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.Island;

public final class OneBlockListener implements Listener {

    private final OneBlockBreaking breaking = new OneBlockBreaking(this);

    final OneBlockService service;
    private final IslandProtectionListener islands;
    final SchedulerPort scheduler;
    final Messages messages;
    final InteractionEffects effects;
    final InteractionEffectPlayer effectPlayer;
    volatile ModeMissions missions = ModeMissions.NONE;
    volatile OneBlockDraws draws = OneBlockDraws.PLAIN;
    volatile @org.jspecify.annotations.Nullable OneBlockMoments moments;
    volatile @org.jspecify.annotations.Nullable OneBlockPhaseLists phaseLists;
    volatile @org.jspecify.annotations.Nullable OneBlockPauses pauses;
    private volatile @org.jspecify.annotations.Nullable OneBlockGates gates;
    private volatile @org.jspecify.annotations.Nullable OneBlockBranches branches;
    volatile @org.jspecify.annotations.Nullable OneBlockProgressBars bars;
    volatile @org.jspecify.annotations.Nullable OneBlockBlockLines blockLines;
    volatile @org.jspecify.annotations.Nullable OneBlockBiomes biomes;
    volatile com.uxplima.uxmskyblock.core.application.oneblock.@org.jspecify.annotations.Nullable OneBlockContributions
            contributions;
    volatile java.util.function.DoubleSupplier luck =
            () -> java.util.concurrent.ThreadLocalRandom.current().nextDouble();

    public OneBlockListener(
            OneBlockService service,
            IslandProtectionListener islands,
            SchedulerPort scheduler,
            Messages messages,
            InteractionEffects effects,
            InteractionEffectPlayer effectPlayer) {
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.islands = Objects.requireNonNull(islands, "islands must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.effects = Objects.requireNonNull(effects, "effects must not be null");
        this.effectPlayer = Objects.requireNonNull(effectPlayer, "effectPlayer must not be null");
    }

    @EventHandler
    public void onWorldLoad(org.bukkit.event.world.WorldLoadEvent event) {
        OneBlockPauses waits = pauses;
        if (waits != null) {
            waits.worldLoaded(event.getWorld());
        }
    }

    public void useBars(OneBlockProgressBars bars) {
        this.bars = Objects.requireNonNull(bars, "bars must not be null");
    }

    void useLuck(java.util.function.DoubleSupplier luck) {
        this.luck = Objects.requireNonNull(luck, "luck must not be null");
    }

    public void useContributions(
            com.uxplima.uxmskyblock.core.application.oneblock.OneBlockContributions contributions) {
        this.contributions = Objects.requireNonNull(contributions, "contributions must not be null");
    }

    public void useBiomes(OneBlockBiomes biomes) {
        this.biomes = Objects.requireNonNull(biomes, "biomes must not be null");
    }

    public void useBlockLines(OneBlockBlockLines blockLines) {
        this.blockLines = Objects.requireNonNull(blockLines, "blockLines must not be null");
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        OneBlockProgressBars shown = bars;
        if (shown != null) {
            shown.forget(event.getPlayer().getUniqueId());
        }
    }

    public void useBranches(OneBlockBranches branches) {
        this.branches = Objects.requireNonNull(branches, "branches must not be null");
    }

    public void useGates(OneBlockGates gates) {
        this.gates = Objects.requireNonNull(gates, "gates must not be null");
    }

    public void usePauses(OneBlockPauses pauses) {
        this.pauses = Objects.requireNonNull(pauses, "pauses must not be null");
    }

    public void usePhaseLists(OneBlockPhaseLists phaseLists) {
        this.phaseLists = Objects.requireNonNull(phaseLists, "phaseLists must not be null");
    }

    public void useMoments(OneBlockMoments moments) {
        this.moments = Objects.requireNonNull(moments, "moments must not be null");
    }

    public void useDraws(OneBlockDraws draws) {
        this.draws = Objects.requireNonNull(draws, "draws must not be null");
    }

    public void useMissions(ModeMissions missions) {
        this.missions = Objects.requireNonNull(missions, "missions must not be null");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Optional<Island> island = islands.findIslandAt(block.getLocation());
        if (island.isEmpty()) {
            return;
        }
        Optional<OneBlockProgressPort.OneBlockIsland> oneBlock =
                service.island(island.get().id());
        if (oneBlock.isEmpty() || !isTheBlock(oneBlock.get(), block)) {
            return;
        }
        OneBlockPauses waits = pauses;
        if (waits != null && waits.holds(island.get().id())) {
            event.setCancelled(true);
            return;
        }
        World world = block.getWorld();
        int x = block.getX();
        int y = block.getY();
        int z = block.getZ();
        Player player = event.getPlayer();
        IslandId id = island.get().id();
        OneBlockBranches ways = branches;
        if (ways != null) {
            java.util.List<String> options = service.branchAhead(id);
            String standing = service.position(id).map(at -> at.phase().key()).orElse("");
            if (!options.isEmpty() && !ways.offer(island.get(), player, standing, options)) {
                layAgain(id, world, x, y, z);
                return;
            }
        }
        OneBlockGates gate = gates;
        if (gate != null) {
            Optional<com.uxplima.uxmskyblock.core.domain.oneblock.OneBlockPhase> ahead = service.phaseAhead(id);
            if (ahead.isPresent() && gate.asks(ahead.get().key())) {
                layAgain(id, world, x, y, z);
                Island owner = island.get();
                gate.ask(
                        owner,
                        player,
                        ahead.get().key(),
                        () -> scheduler.onRegion(
                                world.getName(),
                                x >> 4,
                                z >> 4,
                                () -> service.onBreak(id)
                                        .ifPresent(next -> breaking.counted(owner, player, world, x, y, z, next))));
                return;
            }
        }
        Optional<OneBlockService.Broken> broken = service.onBreak(id);
        if (broken.isEmpty()) {
            return;
        }
        breaking.counted(island.get(), player, world, x, y, z, broken.get());
    }

    private void layAgain(IslandId id, World world, int x, int y, int z) {
        OneBlockDraws drawn = draws;
        String phaseNow = service.position(id).map(at -> at.phase().key()).orElse("");
        scheduler.onRegion(
                world.getName(),
                x >> 4,
                z >> 4,
                () -> service.blockNow(id).ifPresent(again -> {
                    lay(drawn, world, x, y, z, again);
                    var unused = drawn.fill(world, x, y, z, again, phaseNow);
                }));
    }

    void pay(IslandId islandId, String phase, String reward, long cycle, Player player, Runnable payment) {
        if (service.claim(islandId, phase, reward, cycle)) {
            paid(islandId, phase, reward, cycle, player, payment);
        }
    }

    void paid(IslandId islandId, String phase, String reward, long cycle, Player player, Runnable payment) {
        scheduler.async(() -> {
            if (service.record(islandId, phase, reward, cycle)) {
                scheduler.onEntity(player.getUniqueId(), payment);
            }
        });
    }

    private static boolean isTheBlock(OneBlockProgressPort.OneBlockIsland island, Block block) {
        return block.getX() == island.x() && block.getY() == island.y() && block.getZ() == island.z();
    }

    static final double CAUGHT_WITHIN = 3.0;

    static @org.jspecify.annotations.Nullable String comeBack(
            OneBlockDraws draws,
            World world,
            int x,
            int y,
            int z,
            OneBlockService.Broken next,
            Player breaker,
            @org.jspecify.annotations.Nullable String instead) {
        lay(draws, world, x, y, z, instead != null ? instead : next.nextBlock());
        next.creature()
                .ifPresent(creature -> draws.spawn(new Location(world, x + 0.5, y + 1, z + 0.5), creature, breaker));
        return instead != null
                ? null
                : draws.fill(
                        world,
                        x,
                        y,
                        z,
                        next.nextBlock(),
                        next.position().phase().key());
    }

    static void lay(OneBlockDraws draws, World world, int x, int y, int z, String block) {
        draws.lay(world, x, y, z, block);
        putBackOnTop(world, x, y, z);
    }

    /**
     * Puts back on top of the block every player who stood on it and dropped while it was gone.
     *
     * <p>A player's client breaks the block before the server does and sees air at once, so the player
     * standing on it starts to fall, and the block comes back around their feet. From there the game
     * lets them fall through it into the void. Whoever is in the block's column, below its top and not
     * far under it, is set back on it where they stood, looking where they looked.
     */
    static void putBackOnTop(World world, int x, int y, int z) {
        BoundingBox column = new BoundingBox(x, y - CAUGHT_WITHIN, z, x + 1, y + 1, z + 1);
        for (Entity entity : world.getNearbyEntities(column, Player.class::isInstance)) {
            Location at = entity.getLocation();
            if (at.getY() >= y + 1 || at.getY() < y - CAUGHT_WITHIN) {
                continue;
            }
            Location top = new Location(world, at.getX(), y + 1, at.getZ(), at.getYaw(), at.getPitch());
            entity.setFallDistance(0f);
            entity.setVelocity(new Vector(0, 0, 0));
            var unused = entity.teleportAsync(top);
        }
    }

    String phaseTitle(Player player, OneBlockService.Broken next) {
        String key = next.position().phase().key();
        return messages.named(player, "oneblock.phases", key, key);
    }
}
