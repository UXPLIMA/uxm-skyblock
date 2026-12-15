package com.uxplima.uxmskyblock.bukkit.upgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToIntBiFunction;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Mob;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.SpawnerSpawnEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.booster.BoosterCategory;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeDefinition;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;
import org.jspecify.annotations.Nullable;

public final class IslandRates implements Listener {

    public static final UpgradeId MOB_DROPS = UpgradeId.of("mob_drops");

    static final String RATE = "rate_multiplier";

    private final Function<Location, Optional<Island>> islandAt;
    private final ToIntBiFunction<IslandId, UpgradeId> bought;
    private final Supplier<Map<UpgradeId, UpgradeDefinition>> definitions;
    private final ToDoubleBiFunction<IslandId, BoosterCategory> boosters;
    private final SchedulerPort scheduler;
    private final DoubleSupplier random;

    public IslandRates(
            Function<Location, Optional<Island>> islandAt,
            ToIntBiFunction<IslandId, UpgradeId> bought,
            Supplier<Map<UpgradeId, UpgradeDefinition>> definitions,
            ToDoubleBiFunction<IslandId, BoosterCategory> boosters,
            SchedulerPort scheduler,
            DoubleSupplier random) {
        this.islandAt = Objects.requireNonNull(islandAt, "islandAt must not be null");
        this.bought = Objects.requireNonNull(bought, "bought must not be null");
        this.definitions = Objects.requireNonNull(definitions, "definitions must not be null");
        this.boosters = Objects.requireNonNull(boosters, "boosters must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.random = Objects.requireNonNull(random, "random must not be null");
    }

    double rateAt(Location at, UpgradeId upgrade, @Nullable BoosterCategory booster) {
        Optional<Island> island = islandAt.apply(at);
        if (island.isEmpty()) {
            return 1.0;
        }
        IslandId id = island.get().id();
        double rate = upgradeRate(id, upgrade);
        if (booster != null) {
            rate *= Math.max(1.0, boosters.applyAsDouble(id, booster));
        }
        return rate;
    }

    private double upgradeRate(IslandId island, UpgradeId upgrade) {
        UpgradeDefinition definition = definitions.get().get(upgrade);
        if (definition == null) {
            return 1.0;
        }
        return definition
                .getTier(definition.effectiveTier(bought.applyAsInt(island, upgrade)))
                .map(tier -> tier.properties().getOrDefault(RATE, 1.0))
                .map(rate -> Math.max(1.0, rate))
                .orElse(1.0);
    }

    static int times(int count, double rate, double roll) {
        double made = count * rate;
        int whole = (int) Math.floor(made);
        return whole + (roll < made - whole ? 1 : 0);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onGrow(BlockGrowEvent event) {
        BlockState grown = event.getNewState();
        if (!(grown.getBlockData() instanceof Ageable crop)) {
            return;
        }
        double rate = rateAt(event.getBlock().getLocation(), UpgradeId.CROP_GROWTH, BoosterCategory.CROP_GROWTH);
        int stages = times(1, rate, random.getAsDouble()) - 1;
        if (stages <= 0) {
            return;
        }
        BlockData faster = crop.clone();
        ((Ageable) faster).setAge(Math.min(crop.getMaximumAge(), crop.getAge() + stages));
        grown.setBlockData(faster);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(SpawnerSpawnEvent event) {
        CreatureSpawner spawner = event.getSpawner();
        if (spawner == null) {
            return;
        }
        Block block = spawner.getBlock();
        double rate = rateAt(block.getLocation(), UpgradeId.SPAWNER_RATES, BoosterCategory.SPAWNER_RATE);
        if (rate <= 1.0) {
            return;
        }
        scheduler.onRegion(
                block.getWorld().getName(), block.getX() >> 4, block.getZ() >> 4, () -> shorten(block, rate));
    }

    static void shorten(Block block, double rate) {
        if (block.getState() instanceof CreatureSpawner spawner) {
            spawner.setDelay(Math.max(1, (int) (spawner.getDelay() / rate)));
            spawner.update();
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob)) {
            return;
        }
        double rate = rateAt(mob.getLocation(), MOB_DROPS, null);
        if (rate <= 1.0) {
            return;
        }
        List<ItemStack> carried = carried(mob);
        List<ItemStack> more = new ArrayList<>();
        for (ItemStack drop : event.getDrops()) {
            int own = drop.getAmount() - takeCarried(carried, drop);
            int count = drop.getAmount() - own + times(own, rate, random.getAsDouble());
            int max = Math.max(1, drop.getMaxStackSize());
            while (count > 0) {
                ItemStack stack = drop.clone();
                stack.setAmount(Math.min(max, count));
                more.add(stack);
                count -= stack.getAmount();
            }
        }
        event.getDrops().clear();
        event.getDrops().addAll(more);
    }

    static List<ItemStack> carried(Mob mob) {
        List<ItemStack> carried = new ArrayList<>();
        EntityEquipment equipment = mob.getEquipment();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            try {
                ItemStack worn = equipment.getItem(slot);
                if (!worn.isEmpty()) {
                    carried.add(worn.clone());
                }
            } catch (IllegalArgumentException noSuchSlot) {
                // ignored
            }
        }
        if (mob instanceof InventoryHolder holder) {
            for (ItemStack held : holder.getInventory().getContents()) {
                if (held != null && !held.isEmpty()) {
                    carried.add(held.clone());
                }
            }
        }
        return carried;
    }

    static int takeCarried(List<ItemStack> carried, ItemStack drop) {
        int taken = 0;
        for (ItemStack held : carried) {
            if (held.isSimilar(drop)) {
                int take = Math.min(held.getAmount(), drop.getAmount() - taken);
                held.setAmount(held.getAmount() - take);
                taken += take;
            }
        }
        return taken;
    }
}
