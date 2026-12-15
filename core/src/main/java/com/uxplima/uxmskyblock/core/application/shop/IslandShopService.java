package com.uxplima.uxmskyblock.core.application.shop;

import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;

import com.uxplima.uxmskyblock.core.application.bank.IslandBankService;
import com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import com.uxplima.uxmskyblock.core.domain.shop.ShopItemPrice;
import org.jspecify.annotations.Nullable;

public final class IslandShopService {

    public sealed interface TradeResult {

        record Traded(String itemKey, long quantity, long unitPrice, long total, long balanceAfter)
                implements TradeResult {}

        record UnknownItem(String itemKey) implements TradeResult {}

        record CannotAfford(String itemKey, long total, long balance) implements TradeResult {}

        record Refused(
                String itemKey, String reason, @Nullable BankTransactionOutcome bank) implements TradeResult {

            public Refused(String itemKey, String reason) {
                this(itemKey, reason, null);
            }
        }
    }

    private final DynamicPricingEngine pricingEngine;
    private final IslandBankService bankService;

    public IslandShopService(DynamicPricingEngine pricingEngine, IslandBankService bankService) {
        this.pricingEngine = Objects.requireNonNull(pricingEngine, "pricingEngine must not be null");
        this.bankService = Objects.requireNonNull(bankService, "bankService must not be null");
    }

    public List<ShopItemPrice> catalogue() {
        return pricingEngine.getAllPrices().values().stream()
                .sorted(java.util.Comparator.comparing(ShopItemPrice::itemKey))
                .toList();
    }

    public OptionalLong unitPrice(String itemKey) {
        Objects.requireNonNull(itemKey, "itemKey must not be null");
        return pricingEngine.getUnitPrice(normalise(itemKey));
    }

    public TradeResult buy(
            IslandId islandId, PlayerUuid actor, String itemKey, long quantity, ServerNodeId serverNodeId) {
        return trade(islandId, actor, itemKey, quantity, serverNodeId, true);
    }

    public TradeResult sell(
            IslandId islandId, PlayerUuid actor, String itemKey, long quantity, ServerNodeId serverNodeId) {
        return trade(islandId, actor, itemKey, quantity, serverNodeId, false);
    }

    private TradeResult trade(
            IslandId islandId,
            PlayerUuid actor,
            String itemKey,
            long quantity,
            ServerNodeId serverNodeId,
            boolean buying) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(actor, "actor must not be null");
        Objects.requireNonNull(itemKey, "itemKey must not be null");
        Objects.requireNonNull(serverNodeId, "serverNodeId must not be null");
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive: " + quantity);
        }

        String key = normalise(itemKey);
        OptionalLong price = pricingEngine.getUnitPrice(key);
        if (price.isEmpty()) {
            return new TradeResult.UnknownItem(key);
        }

        long unitPrice = price.getAsLong();
        long total;
        try {
            total = Math.multiplyExact(unitPrice, quantity);
        } catch (ArithmeticException tooMuch) {
            return new TradeResult.Refused(key, "The amount asked for is more than any bank can hold.");
        }

        String reason = (buying ? "Shop purchase: " : "Shop sale: ") + quantity + " " + key;
        BankTransactionOutcome outcome = buying
                ? bankService.withdrawFromIsland(islandId, actor, total, reason, serverNodeId)
                : bankService.depositToIsland(islandId, actor, total, reason, serverNodeId);

        if (outcome instanceof BankTransactionOutcome.InsufficientFunds shortfall) {
            return new TradeResult.CannotAfford(key, total, shortfall.currentBalance());
        }
        if (!(outcome instanceof BankTransactionOutcome.Success success)) {
            return new TradeResult.Refused(key, String.valueOf(outcome), outcome);
        }

        if (buying) {
            pricingEngine.recordPurchase(key, quantity);
        } else {
            pricingEngine.recordSale(key, quantity);
        }

        return new TradeResult.Traded(
                key, quantity, unitPrice, total, success.updatedBank().primaryBalanceMinorUnits());
    }

    public BankTransactionOutcome refundPurchase(
            IslandId islandId, PlayerUuid actor, TradeResult.Traded purchase, ServerNodeId serverNodeId) {
        Objects.requireNonNull(purchase, "purchase must not be null");
        return bankService.depositToIsland(
                islandId,
                actor,
                purchase.total(),
                "Shop purchase refund: " + purchase.quantity() + " " + purchase.itemKey(),
                serverNodeId);
    }

    private static String normalise(String itemKey) {
        return itemKey.trim().toUpperCase(java.util.Locale.ROOT);
    }
}
