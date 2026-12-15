package com.uxplima.uxmskyblock.core.application.tradewinds;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

public record Port(String id, int voyageSeconds, List<Good> goods) {

    private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,64}");

    public static final int MAX_VOYAGE_SECONDS = 86_400;

    public Port {
        Objects.requireNonNull(id, "id");
        if (!ID.matcher(id).matches()) {
            throw new IllegalArgumentException("a port's key is from 1 to 64 of a-z, 0-9, _ and -: " + id);
        }
        if (voyageSeconds < 0 || voyageSeconds > MAX_VOYAGE_SECONDS) {
            throw new IllegalArgumentException("a voyage takes from 0 to " + MAX_VOYAGE_SECONDS + " seconds");
        }
        goods = List.copyOf(goods);
        if (goods.stream().map(Good::item).distinct().count() != goods.size()) {
            throw new IllegalArgumentException("port " + id + " names an item twice");
        }
    }

    public Optional<Good> good(String item) {
        return goods.stream().filter(good -> good.item().equals(item)).findFirst();
    }

    public record Good(String item, int lot, long pays, long asks) {
        public Good {
            Objects.requireNonNull(item, "item");
            if (lot < 1 || lot > 64 * 36) {
                throw new IllegalArgumentException("a lot is from 1 to " + 64 * 36 + " items");
            }
            if (pays < 0 || asks < 0) {
                throw new IllegalArgumentException("a price is not below 0");
            }
            if (pays == 0 && asks == 0) {
                throw new IllegalArgumentException(item + " is neither bought nor sold");
            }
            if (asks > 0 && pays >= asks) {
                throw new IllegalArgumentException(item + " is paid for as much as it is asked for, or more");
            }
        }

        public boolean bought() {
            return pays > 0;
        }

        public boolean sold() {
            return asks > 0;
        }
    }
}
