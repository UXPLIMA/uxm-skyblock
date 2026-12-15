package com.uxplima.uxmskyblock.bukkit.stack;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.ItemStack;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.uxplima.uxmlib.packet.display.HologramAppearance;
import com.uxplima.uxmlib.packet.display.HologramPackets;
import com.uxplima.uxmlib.packet.display.PacketHologram;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import org.jspecify.annotations.Nullable;

public final class PacketStackWorld implements StackWorld, Listener {

    private static final double LINE_RISE = 1.25;

    private static final HologramAppearance LOOK = HologramAppearance.defaults()
            .withBillboard(Display.Billboard.CENTER)
            .withAlignment(TextDisplay.TextAlignment.CENTER);

    private final Messages messages;
    private final Scheduler scheduler;
    private final HologramPackets packets;
    private final Map<Where, Line> lines = new ConcurrentHashMap<>();

    private record Where(String world, int x, int y, int z) {

        boolean in(Chunk chunk) {
            return world.equals(chunk.getWorld().getName()) && x >> 4 == chunk.getX() && z >> 4 == chunk.getZ();
        }
    }

    private static final class Line {

        private volatile int size;
        private @Nullable PacketHologram hologram;

        private Line(int size) {
            this.size = size;
        }

        private void takeDown() {
            PacketHologram shown = hologram;
            if (shown != null) {
                shown.remove();
            }
        }
    }

    public PacketStackWorld(Messages messages, Scheduler scheduler, HologramPackets packets) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.packets = Objects.requireNonNull(packets, "packets must not be null");
    }

    @Override
    public void giveBack(Block block, Player breaker) {
        if (!block.getDrops(breaker.getInventory().getItemInMainHand(), breaker).isEmpty()) {
            block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), new ItemStack(block.getType()));
        }
    }

    @Override
    public void show(Block block, int size) {
        show(block.getWorld(), block.getX(), block.getY(), block.getZ(), size);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        drawFrom(event.getChunk());
    }

    public void drawLoaded(Collection<World> worlds) {
        for (World world : worlds) {
            for (Chunk loaded : world.getLoadedChunks()) {
                int x = loaded.getX();
                int z = loaded.getZ();
                scheduler.region(new Location(world, (x << 4) + 8, 0, (z << 4) + 8), () -> {
                    if (world.isChunkLoaded(x, z)) {
                        drawFrom(world.getChunkAt(x, z));
                    }
                });
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        Chunk chunk = event.getChunk();
        lines.entrySet().removeIf(entry -> {
            if (!entry.getKey().in(chunk)) {
                return false;
            }
            entry.getValue().takeDown();
            return true;
        });
    }

    public int showing() {
        return lines.size();
    }

    private void drawFrom(Chunk chunk) {
        BlockStacks.in(chunk).forEach((place, size) -> show(chunk.getWorld(), place.x(), place.y(), place.z(), size));
    }

    private void show(World world, int x, int y, int z, int size) {
        Where where = new Where(world.getName(), x, y, z);
        if (size <= 1) {
            Line gone = lines.remove(where);
            if (gone != null) {
                gone.takeDown();
            }
            return;
        }
        Line held = lines.get(where);
        if (held != null) {
            held.size = size;
            return;
        }
        lines.computeIfAbsent(where, at -> lineAt(new Location(world, x + 0.5, y + LINE_RISE, z + 0.5), size));
    }

    private Line lineAt(Location above, int size) {
        Line line = new Line(size);
        line.hologram =
                PacketHologram.show(packets, scheduler, above, LOOK, viewer -> List.of(lineFor(viewer, line.size)));
        return line;
    }

    private Component lineFor(Player viewer, int size) {
        return messages.render(viewer, "stacking.line", Placeholder.unparsed("size", Integer.toString(size)));
    }
}
