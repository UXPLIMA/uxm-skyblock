package com.uxplima.uxmskyblock.bukkit.trade;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.bukkit.inventory.ItemStack;

final class Trade {

    static final int MOST_OFFERS = 20;

    enum Stage {
        OPEN,
        EXCHANGING,
        CLOSED
    }

    record Offer(int slot, ItemStack item) {
        Offer {
            Objects.requireNonNull(item, "item");
            item = item.clone();
        }

        @Override
        public ItemStack item() {
            return item.clone();
        }
    }

    private static final class Side {
        private final UUID player;
        private final List<Offer> offers = new ArrayList<>();
        private boolean ready;

        Side(UUID player) {
            this.player = player;
        }
    }

    private final Side first;
    private final Side second;
    private Stage stage = Stage.OPEN;

    Trade(UUID first, UUID second) {
        if (Objects.requireNonNull(first, "first").equals(Objects.requireNonNull(second, "second"))) {
            throw new IllegalArgumentException("A player does not trade with themselves");
        }
        this.first = new Side(first);
        this.second = new Side(second);
    }

    synchronized boolean involves(UUID player) {
        return first.player.equals(player) || second.player.equals(player);
    }

    synchronized UUID other(UUID player) {
        return side(player) == first ? second.player : first.player;
    }

    synchronized List<UUID> players() {
        return List.of(first.player, second.player);
    }

    synchronized Stage stage() {
        return stage;
    }

    synchronized List<Offer> offers(UUID player) {
        return List.copyOf(side(player).offers);
    }

    synchronized boolean ready(UUID player) {
        return side(player).ready;
    }

    synchronized boolean offer(UUID player, int slot, ItemStack item) {
        Side side = side(player);
        if (stage != Stage.OPEN
                || item.getType().isAir()
                || side.offers.size() >= MOST_OFFERS
                || side.offers.stream().anyMatch(offer -> offer.slot() == slot)) {
            return false;
        }
        side.offers.add(new Offer(slot, item));
        changed();
        return true;
    }

    synchronized boolean withdraw(UUID player, int index) {
        Side side = side(player);
        if (stage != Stage.OPEN || index < 0 || index >= side.offers.size()) {
            return false;
        }
        side.offers.remove(index);
        changed();
        return true;
    }

    synchronized boolean toggleReady(UUID player) {
        if (stage != Stage.OPEN || (first.offers.isEmpty() && second.offers.isEmpty())) {
            return false;
        }
        Side side = side(player);
        side.ready = !side.ready;
        if (first.ready && second.ready) {
            stage = Stage.EXCHANGING;
            return true;
        }
        return false;
    }

    synchronized void reopen() {
        if (stage == Stage.EXCHANGING) {
            stage = Stage.OPEN;
            changed();
        }
    }

    synchronized boolean close() {
        if (stage == Stage.OPEN) {
            stage = Stage.CLOSED;
            return true;
        }
        return false;
    }

    synchronized void finish() {
        stage = Stage.CLOSED;
    }

    private void changed() {
        first.ready = false;
        second.ready = false;
    }

    private Side side(UUID player) {
        if (first.player.equals(player)) {
            return first;
        }
        if (second.player.equals(player)) {
            return second;
        }
        throw new IllegalArgumentException(player + " is not in this trade");
    }
}
