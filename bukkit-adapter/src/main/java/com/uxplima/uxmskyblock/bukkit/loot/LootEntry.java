package com.uxplima.uxmskyblock.bukkit.loot;

import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.bukkit.inventory.ItemStack;

import com.uxplima.uxmlib.condition.action.ActionList;
import org.jspecify.annotations.Nullable;

public sealed interface LootEntry {

    String rarity();

    int weight();

    record Item(String rarity, int weight, Supplier<ItemStack> made, Span amount, OptionalInt slot)
            implements LootEntry {
        public Item {
            Objects.requireNonNull(rarity, "rarity");
            Objects.requireNonNull(made, "made");
            Objects.requireNonNull(amount, "amount");
            Objects.requireNonNull(slot, "slot");
            made = memoized(made);
        }

        public Item(String rarity, int weight, ItemStack item, Span amount, OptionalInt slot) {
            this(rarity, weight, constant(item), amount, slot);
        }

        public ItemStack item() {
            return made.get().clone();
        }

        private static Supplier<ItemStack> constant(ItemStack item) {
            ItemStack kept = Objects.requireNonNull(item, "item").clone();
            return () -> kept;
        }

        private static Supplier<ItemStack> memoized(Supplier<ItemStack> made) {
            AtomicReference<@Nullable ItemStack> once = new AtomicReference<>();
            return () -> {
                ItemStack item = once.get();
                if (item == null) {
                    item = Objects.requireNonNull(made.get(), "the item made");
                    once.compareAndSet(null, item);
                    item = Objects.requireNonNull(once.get());
                }
                return item;
            };
        }
    }

    record Actions(String rarity, int weight, List<String> lines, ActionList actions) implements LootEntry {
        public Actions {
            Objects.requireNonNull(rarity, "rarity");
            Objects.requireNonNull(actions, "actions");
            lines = List.copyOf(lines);
        }
    }

    record Vanilla(String rarity, int weight, String key) implements LootEntry {
        public Vanilla {
            Objects.requireNonNull(rarity, "rarity");
            Objects.requireNonNull(key, "key");
        }
    }
}
