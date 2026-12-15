package com.uxplima.uxmskyblock.core.application.tradewinds;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.random.RandomGenerator;

import com.uxplima.uxmskyblock.core.application.tradewinds.VoyageEventsPort.Hazard;
import com.uxplima.uxmskyblock.core.application.tradewinds.VoyageEventsPort.Planned;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public final class SeaHazards {

    private static final int STOW_TRIES = 3;

    private static final PlayerUuid NOBODY = PlayerUuid.of(new UUID(0L, 0L));

    public record Chances(double storm, Duration stormDelay, double pirates, long toll, double find) {

        public static final Chances NONE = new Chances(0, Duration.ZERO, 0, 0, 0);

        public Chances {
            Objects.requireNonNull(stormDelay, "stormDelay");
            for (double chance : new double[] {storm, pirates, find}) {
                if (!(chance >= 0 && chance <= 1)) {
                    throw new IllegalArgumentException("a chance is from 0 to 1: " + chance);
                }
            }
            if (stormDelay.isNegative() || stormDelay.compareTo(Duration.ofDays(1)) > 0) {
                throw new IllegalArgumentException("a storm costs from nothing to a day: " + stormDelay);
            }
            if (toll < 0) {
                throw new IllegalArgumentException("a toll is not below 0: " + toll);
            }
        }

        double of(Hazard hazard) {
            return switch (hazard) {
                case STORM -> storm;
                case PIRATES -> pirates;
                case FIND -> find;
                case CUSTOMS -> 0;
            };
        }
    }

    public record Customs(Set<String> contraband, Map<String, Double> chances, long standingLost) {

        public static final Customs NONE = new Customs(Set.of(), Map.of(), 0);

        public Customs {
            contraband = Set.copyOf(contraband);
            chances = Map.copyOf(chances);
            for (double chance : chances.values()) {
                if (!(chance >= 0 && chance <= 1)) {
                    throw new IllegalArgumentException("a chance is from 0 to 1: " + chance);
                }
            }
            if (standingLost < 0) {
                throw new IllegalArgumentException("standing lost is not below 0: " + standingLost);
            }
        }

        double chanceAt(String portId) {
            return chances.getOrDefault(portId, 0.0);
        }
    }

    public sealed interface Struck {

        Planned event();

        record Storm(Planned event, Duration lost, Instant arrives) implements Struck {}

        record Toll(Planned event, long paid) implements Struck {}

        record Boarded(Planned event) implements Struck {}

        record Find(Planned event) implements Struck {}

        record Inspected(Planned event, Map<String, Integer> seized, long standingLost) implements Struck {
            public Inspected {
                seized = Map.copyOf(seized);
            }
        }
    }

    public enum Stowed {
        STOWED,
        NO_ROOM,
        NOT_NOW
    }

    private final VoyageEventsPort port;
    private final PortMarket market;
    private final VoyagesPort voyages;
    private final VesselsPort vessels;
    private final VesselLease lease;
    private final PortMarket.Bank bank;
    private final ServerNodeId node;
    private final Clock clock;
    private final RandomGenerator random;
    private final Function<IslandId, Optional<PlayerUuid>> captainOf;
    private final Chances chances;
    private final PortMarket.Goods goods;
    private final MarketOrdersPort orders;
    private final Customs customs;

    @SuppressWarnings("TooManyParameters")
    public SeaHazards(
            VoyageEventsPort port,
            PortMarket market,
            VoyagesPort voyages,
            VesselsPort vessels,
            VesselLease lease,
            PortMarket.Bank bank,
            ServerNodeId node,
            Clock clock,
            RandomGenerator random,
            Function<IslandId, Optional<PlayerUuid>> captainOf,
            Chances chances,
            PortMarket.Goods goods,
            MarketOrdersPort orders,
            Customs customs) {
        this.port = Objects.requireNonNull(port, "port");
        this.market = Objects.requireNonNull(market, "market");
        this.voyages = Objects.requireNonNull(voyages, "voyages");
        this.vessels = Objects.requireNonNull(vessels, "vessels");
        this.lease = Objects.requireNonNull(lease, "lease");
        this.bank = Objects.requireNonNull(bank, "bank");
        this.node = Objects.requireNonNull(node, "node");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.random = Objects.requireNonNull(random, "random");
        this.captainOf = Objects.requireNonNull(captainOf, "captainOf");
        this.chances = Objects.requireNonNull(chances, "chances");
        this.goods = Objects.requireNonNull(goods, "goods");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.customs = Objects.requireNonNull(customs, "customs");
    }

    public List<Planned> plan(IslandId vessel, String portId, Instant sailed, Instant arrives) {
        List<Planned> planned = new ArrayList<>();
        long span = Duration.between(sailed, arrives).toMillis();
        if (span > 0) {
            for (Hazard hazard : Hazard.values()) {
                if (random.nextDouble() < chances.of(hazard)) {
                    planned.add(new Planned(vessel, hazard, portId, sailed.plusMillis(random.nextLong(span))));
                }
            }
        }
        if (random.nextDouble() < customs.chanceAt(portId)) {
            planned.add(new Planned(vessel, Hazard.CUSTOMS, portId, arrives));
        }
        port.plan(vessel, planned);
        return List.copyOf(planned);
    }

    public List<Struck> strike() {
        List<Struck> struck = new ArrayList<>();
        for (Planned event : port.due(clock.instant())) {
            OptionalLong epoch = lease.hold(event.vessel());
            if (epoch.isEmpty()) {
                continue;
            }
            if (event.hazard() == Hazard.CUSTOMS) {
                inspect(event, epoch.getAsLong()).ifPresent(struck::add);
                continue;
            }
            Optional<VoyagesPort.Voyage> sailing = heldBy(event);
            if (sailing.isEmpty()) {
                port.claim(event);
                continue;
            }
            if (event.hazard() == Hazard.FIND) {
                struck.add(new Struck.Find(event));
                continue;
            }
            if (!port.claim(event)) {
                continue;
            }
            struck.add(
                    event.hazard() == Hazard.STORM ? storm(event, sailing.get(), epoch.getAsLong()) : pirates(event));
        }
        return List.copyOf(struck);
    }

    private Optional<Struck> inspect(Planned event, long epoch) {
        Optional<VoyagesPort.Voyage> voyage =
                voyages.voyage(event.vessel()).filter(one -> one.portId().equals(event.portId()));
        if (voyage.isEmpty()) {
            port.claim(event);
            return Optional.empty();
        }
        if (voyage.get().arrivesAt().isAfter(clock.instant())) {
            return Optional.empty();
        }
        Optional<VesselsPort.Cargo> cargo = vessels.cargo(event.vessel());
        if (cargo.isEmpty()) {
            return Optional.empty();
        }
        byte[] hold = cargo.get().items();
        Map<String, Integer> seized = new java.util.TreeMap<>();
        for (String item : customs.contraband()) {
            int count = goods.count(hold, item);
            Optional<byte[]> without = count == 0 ? Optional.empty() : goods.take(hold, item, count);
            if (without.isPresent()) {
                hold = without.get();
                seized.put(item, count);
            }
        }
        if (seized.isEmpty()) {
            return port.claim(event) ? Optional.of(new Struck.Inspected(event, Map.of(), 0)) : Optional.empty();
        }
        if (!port.stow(
                event, new MarketOrdersPort.HoldWrite(epoch, node, cargo.get().version(), hold))) {
            return Optional.empty();
        }
        long standing = orders.standing(event.vessel(), event.portId());
        long lost = Math.min(standing, customs.standingLost());
        orders.setStanding(event.vessel(), event.portId(), standing - lost);
        return Optional.of(new Struck.Inspected(event, seized, lost));
    }

    private Optional<VoyagesPort.Voyage> heldBy(Planned event) {
        return voyages.voyage(event.vessel())
                .filter(voyage -> voyage.portId().equals(event.portId())
                        && voyage.arrivesAt().isAfter(event.at()));
    }

    private Struck storm(Planned event, VoyagesPort.Voyage sailing, long epoch) {
        Instant later = sailing.arrivesAt().plus(chances.stormDelay());
        boolean held = voyages.setSail(event.vessel(), epoch, node, new VoyagesPort.Voyage(sailing.portId(), later));
        return new Struck.Storm(event, held ? chances.stormDelay() : Duration.ZERO, held ? later : sailing.arrivesAt());
    }

    private Struck pirates(Planned event) {
        if (chances.toll() == 0) {
            return new Struck.Boarded(event);
        }
        PortMarket.Bank.Answer answer;
        try {
            answer = bank.move(
                    event.vessel(),
                    captainOf.apply(event.vessel()).orElse(NOBODY),
                    -chances.toll(),
                    "TradeWinds pirates",
                    "pirates:" + event.vessel().value() + ":" + event.at().toEpochMilli());
        } catch (RuntimeException unanswered) {
            answer = PortMarket.Bank.Answer.UNKNOWN;
        }
        return answer == PortMarket.Bank.Answer.LANDED
                ? new Struck.Toll(event, chances.toll())
                : new Struck.Boarded(event);
    }

    public Stowed stow(Struck.Find find, BiFunction<byte[], Integer, Optional<byte[]>> fill) {
        Planned event = find.event();
        for (int tried = 0; tried < STOW_TRIES; tried++) {
            OptionalLong epoch = lease.hold(event.vessel());
            Optional<VesselsPort.Cargo> cargo = vessels.cargo(event.vessel());
            if (epoch.isEmpty() || cargo.isEmpty()) {
                return Stowed.NOT_NOW;
            }
            Optional<byte[]> after =
                    fill.apply(cargo.get().items(), market.rank(event.vessel()).holdSlots());
            if (after.isEmpty()) {
                return port.claim(event) ? Stowed.NO_ROOM : Stowed.NOT_NOW;
            }
            if (port.stow(
                    event,
                    new MarketOrdersPort.HoldWrite(
                            epoch.getAsLong(), node, cargo.get().version(), after.get()))) {
                return Stowed.STOWED;
            }
        }
        return Stowed.NOT_NOW;
    }
}
