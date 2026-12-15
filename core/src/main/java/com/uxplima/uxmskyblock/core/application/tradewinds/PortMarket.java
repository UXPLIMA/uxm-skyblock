package com.uxplima.uxmskyblock.core.application.tradewinds;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.result.Result;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public final class PortMarket {

    private final MarketOrders ordering = new MarketOrders(this);

    private static final int NEW_KEYS_PER_CALL = 3;

    static final int STOW_TRIES = 3;

    public interface Bank {

        enum Answer {
            LANDED,
            NO_FUNDS,
            REFUSED,
            NOT_NOW,
            UNKNOWN
        }

        Answer move(IslandId vessel, PlayerUuid actor, long delta, String reason, String key);

        boolean here(IslandId vessel);
    }

    public interface Goods {

        int count(byte[] hold, String item);

        Optional<byte[]> take(byte[] hold, String item, int count);

        Optional<byte[]> stow(byte[] hold, int slots, String item, int count);
    }

    public sealed interface Where {

        record Adrift() implements Where {}

        record Sailing(String portId, Instant arrivesAt) implements Where {}

        record Docked(String portId) implements Where {}
    }

    public record Deal(String item, int count, long amount) {}

    final VesselsPort vessels;
    private final VoyagesPort voyages;
    final MarketOrdersPort orders;
    final VesselLease lease;
    final Bank bank;
    final Goods goods;
    private final Standing standing;
    private final Ranks ranks;
    final ServerNodeId node;
    private final Clock clock;
    private final Map<IslandId, ReentrantLock> locks = new ConcurrentHashMap<>();
    private volatile MarketPrices prices = MarketPrices.none();
    private volatile Set<String> contraband = Set.of();
    private volatile Set<String> smugglers = Set.of();
    private volatile DailyDemand demand = DailyDemand.NONE;

    @SuppressWarnings("TooManyParameters")
    public PortMarket(
            VesselsPort vessels,
            VoyagesPort voyages,
            MarketOrdersPort orders,
            VesselLease lease,
            Bank bank,
            Goods goods,
            Standing standing,
            Ranks ranks,
            ServerNodeId node,
            Clock clock) {
        this.vessels = Objects.requireNonNull(vessels, "vessels");
        this.voyages = Objects.requireNonNull(voyages, "voyages");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.lease = Objects.requireNonNull(lease, "lease");
        this.bank = Objects.requireNonNull(bank, "bank");
        this.goods = Objects.requireNonNull(goods, "goods");
        this.standing = Objects.requireNonNull(standing, "standing");
        this.ranks = Objects.requireNonNull(ranks, "ranks");
        this.node = Objects.requireNonNull(node, "node");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void usePrices(MarketPrices prices) {
        this.prices = Objects.requireNonNull(prices, "prices");
    }

    public void useContraband(Set<String> items, Set<String> takers) {
        this.contraband = Set.copyOf(items);
        this.smugglers = Set.copyOf(takers);
    }

    public void useDemand(DailyDemand demand) {
        this.demand = Objects.requireNonNull(demand, "demand");
    }

    public boolean wanted(Port port, String item) {
        return demand.wanted(port, clock.instant()).contains(item);
    }

    public boolean takes(Port port, String item) {
        return !contraband.contains(item) || smugglers.contains(port.id());
    }

    public Where where(IslandId vessel) {
        Optional<VoyagesPort.Voyage> voyage = voyages.voyage(vessel);
        if (voyage.isEmpty()) {
            return new Where.Adrift();
        }
        return voyage.get().arrivesAt().isAfter(clock.instant())
                ? new Where.Sailing(voyage.get().portId(), voyage.get().arrivesAt())
                : new Where.Docked(voyage.get().portId());
    }

    public Result<Instant, String> sail(IslandId vessel, Port port) {
        Objects.requireNonNull(port, "port");
        if (where(vessel) instanceof Where.Docked docked && docked.portId().equals(port.id())) {
            return Result.err("tradewinds.sail.already_there");
        }
        OptionalLong epoch = lease.hold(vessel);
        if (epoch.isEmpty()) {
            return Result.err("tradewinds.hold.elsewhere");
        }
        Instant arrives = clock.instant().plusSeconds(port.voyageSeconds());
        return voyages.setSail(vessel, epoch.getAsLong(), node, new VoyagesPort.Voyage(port.id(), arrives))
                ? Result.ok(arrives)
                : Result.err("tradewinds.hold.elsewhere");
    }

    public Result<Instant, String> moveTo(IslandId vessel, Port port) {
        Objects.requireNonNull(port, "port");
        OptionalLong epoch = lease.hold(vessel);
        if (epoch.isEmpty()) {
            return Result.err("tradewinds.hold.elsewhere");
        }
        Instant now = clock.instant();
        return voyages.setSail(vessel, epoch.getAsLong(), node, new VoyagesPort.Voyage(port.id(), now))
                ? Result.ok(now)
                : Result.err("tradewinds.hold.elsewhere");
    }

    public Result<Ranks.Rank, String> setRank(IslandId vessel, String rankId) {
        Optional<Ranks.Rank> rank = ranks.named(rankId);
        if (rank.isEmpty()) {
            return Result.err("isadmin.tradewinds.unknown_rank");
        }
        return orders.setTradeVolume(vessel, rank.get().volume())
                ? Result.ok(rank.get())
                : Result.err("isadmin.tradewinds.not_vessel");
    }

    public void setStanding(IslandId vessel, Port port, long standing) {
        if (standing < 0) {
            throw new IllegalArgumentException("a standing is not below 0: " + standing);
        }
        orders.setStanding(vessel, port.id(), standing);
    }

    public Ranks.Rank rank(IslandId vessel) {
        return ranks.of(orders.tradeVolume(vessel));
    }

    public long pays(IslandId vessel, Port port, Port.Good good) {
        return paid(port, good, 0, orders.standing(vessel, port.id()));
    }

    long paid(Port port, Port.Good good, int after, long held) {
        return standing.pays(demand.priced(port, prices.pricedAfter(port, good, after), clock.instant()), held);
    }

    long asked(Port port, Port.Good good, int after, long held) {
        return standing.asks(prices.pricedAfter(port, good, after), held);
    }

    public long asks(IslandId vessel, Port port, Port.Good good) {
        long held = orders.standing(vessel, port.id());
        long asks = asked(port, good, 0, held);
        if (!good.bought()) {
            return asks;
        }
        return Math.max(asks, paid(port, good, -good.lot(), held) + 1);
    }

    public Result<Deal, String> sell(IslandId vessel, PlayerUuid actor, Port port, Port.Good good) {
        if (!good.bought()) {
            return Result.err("tradewinds.market.not_bought");
        }
        if (!takes(port, good.item())) {
            return Result.err("tradewinds.market.contraband");
        }
        ReentrantLock held = lockOf(vessel);
        held.lock();
        try {
            Optional<String> away = away(vessel, port);
            if (away.isPresent()) {
                return Result.err(away.get());
            }
            OptionalLong epoch = lease.hold(vessel);
            if (epoch.isEmpty()) {
                return Result.err("tradewinds.hold.elsewhere");
            }
            Optional<VesselsPort.Cargo> cargo = vessels.cargo(vessel);
            if (cargo.isEmpty()) {
                return Result.err("tradewinds.hold.not_vessel");
            }
            Optional<byte[]> after = goods.take(cargo.get().items(), good.item(), good.lot());
            if (after.isEmpty()) {
                return Result.err("tradewinds.market.too_few");
            }
            long amount = Math.multiplyExact(pays(vessel, port, good), (long) good.lot());
            MarketOrdersPort.Order order = new MarketOrdersPort.Order(
                    UUID.randomUUID(),
                    vessel,
                    port.id(),
                    MarketOrdersPort.Kind.SALE,
                    good.item(),
                    good.lot(),
                    amount,
                    actor,
                    MarketOrdersPort.State.OWED,
                    0);
            if (!orders.recordSale(
                    order,
                    new MarketOrdersPort.HoldWrite(
                            epoch.getAsLong(), node, cargo.get().version(), after.get()))) {
                return Result.err("tradewinds.market.busy");
            }
            prices.traded(port, good, good.lot());
            if (ask(order, amount, NEW_KEYS_PER_CALL) == Bank.Answer.LANDED) {
                orders.settle(order.id(), MarketOrdersPort.State.OWED, MarketOrdersPort.State.DONE);
            }
            return Result.ok(new Deal(good.item(), good.lot(), amount));
        } finally {
            held.unlock();
        }
    }

    public Result<Deal, String> buy(IslandId vessel, PlayerUuid actor, Port port, Port.Good good) {
        if (!good.sold()) {
            return Result.err("tradewinds.market.not_sold");
        }
        ReentrantLock held = lockOf(vessel);
        held.lock();
        try {
            Optional<String> away = away(vessel, port);
            if (away.isPresent()) {
                return Result.err(away.get());
            }
            if (lease.hold(vessel).isEmpty()) {
                return Result.err("tradewinds.hold.elsewhere");
            }
            Optional<VesselsPort.Cargo> cargo = vessels.cargo(vessel);
            if (cargo.isEmpty()) {
                return Result.err("tradewinds.hold.not_vessel");
            }
            if (goods.stow(cargo.get().items(), rank(vessel).holdSlots(), good.item(), good.lot())
                    .isEmpty()) {
                return Result.err("tradewinds.hold.full");
            }
            long amount = Math.multiplyExact(asks(vessel, port, good), (long) good.lot());
            MarketOrdersPort.Order order = new MarketOrdersPort.Order(
                    UUID.randomUUID(),
                    vessel,
                    port.id(),
                    MarketOrdersPort.Kind.PURCHASE,
                    good.item(),
                    good.lot(),
                    amount,
                    actor,
                    MarketOrdersPort.State.PAYING,
                    0);
            orders.recordPurchase(order);
            return switch (ask(order, -amount, NEW_KEYS_PER_CALL)) {
                case LANDED -> {
                    prices.traded(port, good, -good.lot());
                    yield ordering.stow(order);
                }
                case NO_FUNDS -> {
                    orders.settle(order.id(), MarketOrdersPort.State.PAYING, MarketOrdersPort.State.CANCELLED);
                    yield Result.err("tradewinds.market.no_funds");
                }
                case REFUSED, NOT_NOW, UNKNOWN -> Result.err("tradewinds.market.pending");
            };
        } finally {
            held.unlock();
        }
    }

    public int recoverAll() {
        int settled = 0;
        for (IslandId vessel : orders.vesselsWithOpenOrders()) {
            settled += ordering.recover(vessel);
        }
        return settled;
    }

    boolean carryOn(MarketOrdersPort.Order order) {
        return switch (order.state()) {
            case OWED ->
                ask(order, order.amount(), 1) == Bank.Answer.LANDED
                        && orders.settle(order.id(), MarketOrdersPort.State.OWED, MarketOrdersPort.State.DONE);
            case PAYING ->
                switch (ask(order, -order.amount(), 1)) {
                    case LANDED -> ordering.stow(order).isOk();
                    case NO_FUNDS ->
                        orders.settle(order.id(), MarketOrdersPort.State.PAYING, MarketOrdersPort.State.CANCELLED);
                    case REFUSED, NOT_NOW, UNKNOWN -> false;
                };
            case REFUNDING -> refund(order);
            case DONE, CANCELLED, REFUNDED -> false;
        };
    }

    boolean refund(MarketOrdersPort.Order order) {
        MarketOrdersPort.Order refunding = orders.find(order.id()).orElse(order);
        return ordering.askUnder(refunding, order.amount(), 1, "refund") == Bank.Answer.LANDED
                && orders.settle(order.id(), MarketOrdersPort.State.REFUNDING, MarketOrdersPort.State.REFUNDED);
    }

    private Bank.Answer ask(MarketOrdersPort.Order order, long delta, int newKeys) {
        return ordering.askUnder(order, delta, newKeys, delta >= 0 ? "pay" : "charge");
    }

    Bank.Answer askOnce(MarketOrdersPort.Order order, long delta, String reason, String purpose, int attempt) {
        try {
            return bank.move(order.vessel(), order.actor(), delta, reason, order.id() + ":" + purpose + ":" + attempt);
        } catch (RuntimeException unanswered) {
            return Bank.Answer.UNKNOWN;
        }
    }

    private Optional<String> away(IslandId vessel, Port port) {
        return switch (where(vessel)) {
            case Where.Docked docked when docked.portId().equals(port.id()) -> Optional.empty();
            case Where.Sailing sailing -> Optional.of("tradewinds.market.at_sea");
            default -> Optional.of("tradewinds.market.not_docked");
        };
    }

    public void forget(IslandId islandId) {
        ReentrantLock lock = locks.get(islandId);
        if (lock == null || !lock.isLocked()) {
            locks.remove(islandId);
        }
    }

    ReentrantLock lockOf(IslandId vessel) {
        return locks.computeIfAbsent(vessel, key -> new ReentrantLock());
    }

    public int recover(IslandId vessel) {
        return ordering.recover(vessel);
    }
}
