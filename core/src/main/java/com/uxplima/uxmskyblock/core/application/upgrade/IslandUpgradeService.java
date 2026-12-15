package com.uxplima.uxmskyblock.core.application.upgrade;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.application.bank.IslandBankPort;
import com.uxplima.uxmskyblock.core.application.island.IslandAuthorityPort;
import com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome;
import com.uxplima.uxmskyblock.core.domain.bank.IslandBank;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.IslandAuthorityRecord;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeDefinition;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradePurchaseOutcome;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeTier;
import org.jspecify.annotations.Nullable;

public final class IslandUpgradeService {

    private static final Logger LOGGER = Logger.getLogger(IslandUpgradeService.class.getName());

    private final IslandUpgradeStoragePort storagePort;
    private final Map<UpgradeId, UpgradeDefinition> definitions;
    private final java.util.concurrent.ConcurrentMap<IslandId, java.util.concurrent.ConcurrentMap<UpgradeId, Integer>>
            tierCache = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Set<IslandId> loadingIslands =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    private final @Nullable IslandBankPort bankPort;
    private final @Nullable IslandAuthorityPort authorityPort;

    public IslandUpgradeService(IslandUpgradeStoragePort storagePort, Map<UpgradeId, UpgradeDefinition> definitions) {
        this(storagePort, definitions, null, null);
    }

    public IslandUpgradeService(
            IslandUpgradeStoragePort storagePort,
            Map<UpgradeId, UpgradeDefinition> definitions,
            @Nullable IslandBankPort bankPort,
            @Nullable IslandAuthorityPort authorityPort) {
        this.storagePort = Objects.requireNonNull(storagePort, "storagePort");
        this.definitions = (definitions == null) ? Map.of() : Map.copyOf(definitions);
        this.bankPort = bankPort;
        this.authorityPort = authorityPort;
    }

    @FunctionalInterface
    public interface UpgradeApplied {
        void upgraded(IslandId islandId, UpgradeId upgradeId, int newTier);
    }

    private final java.util.List<UpgradeApplied> listeners = new java.util.concurrent.CopyOnWriteArrayList<>();

    public void whenUpgraded(UpgradeApplied listener) {
        listeners.add(Objects.requireNonNull(listener, "listener must not be null"));
    }

    public boolean canPurchase() {
        return bankPort != null && authorityPort != null;
    }

    public UpgradePurchaseOutcome purchaseUpgrade(
            IslandId islandId, UpgradeId upgradeId, UUID actorUuid, ServerNodeId serverNodeId) {
        Objects.requireNonNull(islandId, "islandId");
        Objects.requireNonNull(upgradeId, "upgradeId");
        Objects.requireNonNull(actorUuid, "actorUuid");
        Objects.requireNonNull(serverNodeId, "serverNodeId");
        if (bankPort == null || authorityPort == null) {
            return new UpgradePurchaseOutcome.PaymentFailed(
                    UpgradePurchaseOutcome.PaymentFailed.Kind.UNAVAILABLE, "Upgrades cannot be bought on this server.");
        }

        Optional<IslandAuthorityRecord> optAuthority = authorityPort.findAuthority(islandId);
        if (optAuthority.isEmpty()) {
            return new UpgradePurchaseOutcome.PaymentFailed(
                    UpgradePurchaseOutcome.PaymentFailed.Kind.ELSEWHERE,
                    "No authority record found for island " + islandId);
        }
        IslandAuthorityRecord authority = optAuthority.get();
        if (!authority.authoritativeNode().equals(serverNodeId)) {
            return new UpgradePurchaseOutcome.PaymentFailed(
                    UpgradePurchaseOutcome.PaymentFailed.Kind.ELSEWHERE,
                    "This server does not hold authority for island " + islandId + " (held by "
                            + authority.authoritativeNode() + ")");
        }
        if (authority.leaseExpiresAt().isBefore(java.time.Instant.now())) {
            return new UpgradePurchaseOutcome.PaymentFailed(
                    UpgradePurchaseOutcome.PaymentFailed.Kind.ELSEWHERE,
                    "Authority lease expired at " + authority.leaseExpiresAt() + " for island " + islandId);
        }

        return purchaseUpgrade(
                islandId, upgradeId, actorUuid, bankPort, serverNodeId.value(), authority.authorityEpoch());
    }

    public Map<UpgradeId, UpgradeDefinition> definitions() {
        return definitions;
    }

    public Optional<UpgradeDefinition> getDefinition(UpgradeId upgradeId) {
        return Optional.ofNullable(definitions.get(upgradeId));
    }

    public boolean isCached(IslandId islandId) {
        return tierCache.containsKey(islandId);
    }

    public int getCachedTier(IslandId islandId, UpgradeId upgradeId) {
        Objects.requireNonNull(islandId, "islandId");
        Objects.requireNonNull(upgradeId, "upgradeId");
        java.util.concurrent.ConcurrentMap<UpgradeId, Integer> islandTiers = tierCache.get(islandId);
        if (islandTiers != null) {
            Integer cached = islandTiers.get(upgradeId);
            if (cached != null) {
                return cached;
            }
        }
        return 0;
    }

    @SuppressWarnings("FutureReturnValueIgnored")
    public void refreshCacheAsync(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId");
        if (loadingIslands.add(islandId)) {
            java.util.concurrent.CompletableFuture.runAsync(() -> {
                try {
                    warmCache(islandId);
                } finally {
                    loadingIslands.remove(islandId);
                }
            });
        }
    }

    public void warmCache(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId");
        Map<UpgradeId, Integer> upgrades = storagePort.getUpgrades(islandId);
        tierCache.put(islandId, new java.util.concurrent.ConcurrentHashMap<>(upgrades));
    }

    public void invalidateCache(IslandId islandId) {
        tierCache.remove(islandId);
    }

    public int getCurrentTier(IslandId islandId, UpgradeId upgradeId) {
        Objects.requireNonNull(islandId, "islandId");
        Objects.requireNonNull(upgradeId, "upgradeId");
        java.util.concurrent.ConcurrentMap<UpgradeId, Integer> islandTiers = tierCache.get(islandId);
        if (islandTiers != null) {
            Integer cached = islandTiers.get(upgradeId);
            if (cached != null) {
                return cached;
            }
        }
        int tier = storagePort.getUpgradeTier(islandId, upgradeId);
        tierCache
                .computeIfAbsent(islandId, k -> new java.util.concurrent.ConcurrentHashMap<>())
                .put(upgradeId, tier);
        return tier;
    }

    public Map<UpgradeId, Integer> standing(Map<UpgradeId, Integer> bought) {
        Objects.requireNonNull(bought, "bought");
        Map<UpgradeId, Integer> standing = new java.util.HashMap<>(bought);
        definitions.forEach((id, definition) -> standing.put(id, definition.effectiveTier(bought.getOrDefault(id, 0))));
        return Map.copyOf(standing);
    }

    public Map<UpgradeId, Integer> getAllUpgrades(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId");
        return storagePort.getUpgrades(islandId);
    }

    public UpgradePurchaseOutcome purchaseUpgrade(
            IslandId islandId,
            UpgradeId upgradeId,
            UUID actorUuid,
            IslandBankPort bankPort,
            String currentNode,
            long expectedEpoch) {

        Objects.requireNonNull(islandId, "islandId");
        Objects.requireNonNull(upgradeId, "upgradeId");
        Objects.requireNonNull(actorUuid, "actorUuid");
        Objects.requireNonNull(bankPort, "bankPort");
        Objects.requireNonNull(currentNode, "currentNode");

        UpgradeDefinition definition = definitions.get(upgradeId);
        if (definition == null) {
            return new UpgradePurchaseOutcome.UpgradeNotFound(upgradeId);
        }

        int currentTier = storagePort.getUpgradeTier(islandId, upgradeId);
        int standingOn = definition.effectiveTier(currentTier);
        if (standingOn >= definition.maxTier()) {
            return new UpgradePurchaseOutcome.MaxTierReached(upgradeId, standingOn);
        }

        int nextTierNum = standingOn + 1;
        UpgradeTier nextTier = definition.getTier(nextTierNum).orElseThrow();

        boolean charged = false;
        if (nextTier.costMinorUnits() > 0) {
            IslandBank bank = bankPort.findBankByIslandId(islandId).orElseGet(() -> bankPort.createBank(islandId));

            UUID operationId = UUID.randomUUID();
            String idempotencyKey = "upg-" + upgradeId.key() + "-" + nextTierNum + "-" + operationId;
            String reason = "Upgrade " + upgradeId.key() + " to tier " + nextTierNum;

            Optional<PaidTierMove> together = storagePort.chargeAndMoveTier(new TierPurchase(
                    islandId,
                    upgradeId,
                    currentTier,
                    nextTierNum,
                    actorUuid,
                    nextTier.currencyId(),
                    nextTier.costMinorUnits(),
                    reason,
                    currentNode,
                    expectedEpoch,
                    bank.version(),
                    operationId,
                    idempotencyKey));
            if (together.isPresent()) {
                return settle(together.get(), islandId, upgradeId, nextTierNum, nextTier);
            }

            BankTransactionOutcome bankOutcome = bankPort.executeTransaction(
                    islandId,
                    actorUuid,
                    nextTier.currencyId(),
                    2,
                    -nextTier.costMinorUnits(),
                    reason,
                    currentNode,
                    expectedEpoch,
                    bank.version(),
                    operationId,
                    idempotencyKey);

            if (bankOutcome instanceof BankTransactionOutcome.InsufficientFunds rej) {
                return new UpgradePurchaseOutcome.InsufficientFunds(nextTier.costMinorUnits(), rej.currentBalance());
            } else if (!(bankOutcome instanceof BankTransactionOutcome.Success)) {
                return new UpgradePurchaseOutcome.PaymentFailed(
                        UpgradePurchaseOutcome.PaymentFailed.Kind.BANK_REFUSED,
                        "Bank transaction failed: " + bankOutcome,
                        bankOutcome);
            }
            charged = true;
        }

        boolean applied = storagePort.compareAndSetUpgradeTier(islandId, upgradeId, currentTier, nextTierNum);
        if (!applied) {
            if (charged) {
                refund(islandId, upgradeId, actorUuid, bankPort, currentNode, expectedEpoch, nextTier, nextTierNum);
            }
            invalidateCache(islandId);
            return new UpgradePurchaseOutcome.PaymentFailed(
                    UpgradePurchaseOutcome.PaymentFailed.Kind.RACED,
                    "Another purchase moved this upgrade first. Nothing was charged.");
        }
        return moved(islandId, upgradeId, nextTierNum, nextTier);
    }

    private UpgradePurchaseOutcome settle(
            PaidTierMove result, IslandId islandId, UpgradeId upgradeId, int nextTierNum, UpgradeTier nextTier) {
        if (result instanceof PaidTierMove.Moved) {
            return moved(islandId, upgradeId, nextTierNum, nextTier);
        }
        if (result instanceof PaidTierMove.Refused refused) {
            if (refused.outcome() instanceof BankTransactionOutcome.InsufficientFunds rej) {
                return new UpgradePurchaseOutcome.InsufficientFunds(nextTier.costMinorUnits(), rej.currentBalance());
            }
            return new UpgradePurchaseOutcome.PaymentFailed(
                    UpgradePurchaseOutcome.PaymentFailed.Kind.BANK_REFUSED,
                    "Bank transaction failed: " + refused.outcome(),
                    refused.outcome());
        }
        invalidateCache(islandId);
        return new UpgradePurchaseOutcome.PaymentFailed(
                UpgradePurchaseOutcome.PaymentFailed.Kind.RACED,
                "Another purchase moved this upgrade first. Nothing was charged.");
    }

    private UpgradePurchaseOutcome moved(
            IslandId islandId, UpgradeId upgradeId, int nextTierNum, UpgradeTier nextTier) {
        tierCache
                .computeIfAbsent(islandId, k -> new java.util.concurrent.ConcurrentHashMap<>())
                .put(upgradeId, nextTierNum);
        announce(islandId, upgradeId, nextTierNum);
        return new UpgradePurchaseOutcome.Success(upgradeId, nextTierNum, nextTier.costMinorUnits());
    }

    private void announce(IslandId islandId, UpgradeId upgradeId, int newTier) {
        for (UpgradeApplied listener : listeners) {
            try {
                listener.upgraded(islandId, upgradeId, newTier);
            } catch (RuntimeException e) {
                LOGGER.log(
                        Level.WARNING,
                        e,
                        () -> "An upgrade listener failed after " + upgradeId.key() + " moved to tier " + newTier
                                + " on island " + islandId + ". The purchase itself stands.");
            }
        }
    }

    private void refund(
            IslandId islandId,
            UpgradeId upgradeId,
            UUID actorUuid,
            IslandBankPort bankPort,
            String currentNode,
            long expectedEpoch,
            UpgradeTier tier,
            int attemptedTier) {
        try {
            IslandBank bank = bankPort.findBankByIslandId(islandId).orElseGet(() -> bankPort.createBank(islandId));
            UUID operationId = UUID.randomUUID();
            BankTransactionOutcome outcome = bankPort.executeTransaction(
                    islandId,
                    actorUuid,
                    tier.currencyId(),
                    2,
                    tier.costMinorUnits(),
                    "Refund for upgrade " + upgradeId.key() + " tier " + attemptedTier,
                    currentNode,
                    expectedEpoch,
                    bank.version(),
                    operationId,
                    "upg-refund-" + upgradeId.key() + "-" + attemptedTier + "-" + operationId);
            if (!(outcome instanceof BankTransactionOutcome.Success)) {
                LOGGER.log(
                        Level.SEVERE,
                        "Upgrade refund was refused. island={0} upgrade={1} tier={2} amount={3} outcome={4}",
                        new Object[] {islandId, upgradeId.key(), attemptedTier, tier.costMinorUnits(), outcome});
            }
        } catch (RuntimeException e) {
            LOGGER.log(
                    Level.SEVERE,
                    "Upgrade refund threw. island=" + islandId + " upgrade=" + upgradeId.key() + " amount="
                            + tier.costMinorUnits(),
                    e);
        }
    }
}
