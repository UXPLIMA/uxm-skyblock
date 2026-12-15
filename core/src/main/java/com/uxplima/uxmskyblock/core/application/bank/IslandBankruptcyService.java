package com.uxplima.uxmskyblock.core.application.bank;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;

import com.uxplima.uxmskyblock.core.application.island.IslandAuthorityPort;
import com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome;
import com.uxplima.uxmskyblock.core.domain.bank.BankruptcyCycleResult;
import com.uxplima.uxmskyblock.core.domain.bank.BankruptcyRemediationResult;
import com.uxplima.uxmskyblock.core.domain.bank.BankruptcyStatus;
import com.uxplima.uxmskyblock.core.domain.bank.IslandBank;
import com.uxplima.uxmskyblock.core.domain.bank.IslandBankruptcyRecord;
import com.uxplima.uxmskyblock.core.domain.bank.IslandUpkeepPolicy;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.IslandAuthorityOutcome;
import com.uxplima.uxmskyblock.core.domain.island.IslandAuthorityRecord;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public final class IslandBankruptcyService {

    public static final UUID SYSTEM_UPKEEP_ACTOR =
            UUID.nameUUIDFromBytes("island-upkeep-actor".getBytes(StandardCharsets.UTF_8));

    private final IslandBankruptcyStoragePort bankruptcyStoragePort;
    private final IslandBankPort bankPort;
    private final IslandAuthorityPort authorityPort;
    private final Supplier<IslandUpkeepPolicy> policySupplier;
    private final ConcurrentMap<IslandId, IslandBankruptcyRecord> bankruptcyCache = new ConcurrentHashMap<>();

    public static final int DEFAULT_AUTHORITY_LEASE_SECONDS = 600;

    private final int authorityLeaseSeconds;

    public IslandBankruptcyService(
            IslandBankruptcyStoragePort bankruptcyStoragePort,
            IslandBankPort bankPort,
            IslandAuthorityPort authorityPort,
            Supplier<IslandUpkeepPolicy> policySupplier) {
        this(bankruptcyStoragePort, bankPort, authorityPort, policySupplier, DEFAULT_AUTHORITY_LEASE_SECONDS);
    }

    public IslandBankruptcyService(
            IslandBankruptcyStoragePort bankruptcyStoragePort,
            IslandBankPort bankPort,
            IslandAuthorityPort authorityPort,
            Supplier<IslandUpkeepPolicy> policySupplier,
            int authorityLeaseSeconds) {
        if (authorityLeaseSeconds < 1) {
            throw new IllegalArgumentException("authorityLeaseSeconds must be >= 1: " + authorityLeaseSeconds);
        }
        this.authorityLeaseSeconds = authorityLeaseSeconds;
        this.bankruptcyStoragePort =
                Objects.requireNonNull(bankruptcyStoragePort, "bankruptcyStoragePort must not be null");
        this.bankPort = Objects.requireNonNull(bankPort, "bankPort must not be null");
        this.authorityPort = Objects.requireNonNull(authorityPort, "authorityPort must not be null");
        this.policySupplier = Objects.requireNonNull(policySupplier, "policySupplier must not be null");

        try {
            List<IslandBankruptcyRecord> active = this.bankruptcyStoragePort.findAllBankruptcies();
            warmCache(active);
        } catch (Exception ignored) {
            // ignored
        }
    }

    public void warmCache(Collection<IslandBankruptcyRecord> records) {
        if (records != null) {
            for (IslandBankruptcyRecord r : records) {
                if (r != null) {
                    bankruptcyCache.put(r.islandId(), r);
                }
            }
        }
    }

    public BankruptcyCycleResult processUpkeepCycle(
            IslandId islandId, int memberCount, Instant now, ServerNodeId serverNodeId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(now, "now must not be null");
        Objects.requireNonNull(serverNodeId, "serverNodeId must not be null");

        IslandUpkeepPolicy policy = policySupplier.get();
        if (!policy.enabled()) {
            return new BankruptcyCycleResult.SkippedDisabled();
        }

        long fee = policy.calculateUpkeepFee(memberCount);
        long period = policy.periodOf(now);
        IslandBankruptcyRecord record = getBankruptcyRecord(islandId, now);
        if (record.charged(period)) {
            return new BankruptcyCycleResult.AlreadyCharged(period);
        }

        Optional<IslandAuthorityRecord> authority = authorityPort.findAuthority(islandId);
        if (authority.isPresent()
                && !authority.get().authoritativeNode().equals(serverNodeId)
                && !authority.get().isExpired(now)) {
            return new BankruptcyCycleResult.HeldElsewhere(authority.get().authoritativeNode());
        }

        String idempotencyKey = "upkeep-" + islandId.value() + "-" + period;
        UUID opId = UUID.nameUUIDFromBytes(idempotencyKey.getBytes(StandardCharsets.UTF_8));
        Optional<IslandBank> optBank = bankPort.findBankByIslandId(islandId);
        BankTransactionOutcome outcome = optBank.isEmpty()
                ? new BankTransactionOutcome.BankNotFound("no bank for island " + islandId.value())
                : bankPort.executeTransaction(
                        islandId,
                        SYSTEM_UPKEEP_ACTOR,
                        "PRIMARY",
                        2,
                        -fee,
                        "Automated island upkeep fee",
                        serverNodeId.value(),
                        resolveAuthorityEpoch(authority, islandId, serverNodeId),
                        optBank.get().version(),
                        opId,
                        idempotencyKey);

        if (outcome instanceof BankTransactionOutcome.Success success) {
            IslandBankruptcyRecord paid = record.debtMinorUnits() == 0 ? record.toSolvent(now) : record;
            remember(paid.chargedFor(period));
            return new BankruptcyCycleResult.Paid(fee, success.updatedBank().primaryBalanceMinorUnits());
        }
        if (outcome instanceof BankTransactionOutcome.DuplicateOperation duplicate
                && "APPLIED".equals(duplicate.status())) {
            remember(record.chargedFor(period));
            return new BankruptcyCycleResult.AlreadyCharged(period);
        }
        if (!(outcome instanceof BankTransactionOutcome.InsufficientFunds
                || outcome instanceof BankTransactionOutcome.BankNotFound
                || outcome instanceof BankTransactionOutcome.DuplicateOperation)) {
            return new BankruptcyCycleResult.Deferred(outcome.getClass().getSimpleName());
        }
        record = record.chargedFor(period);

        if (record.status() == BankruptcyStatus.SOLVENT) {
            Instant graceDeadline = now.plus(policy.graceDuration());
            IslandBankruptcyRecord updated = record.toGrace(fee, graceDeadline, now);
            remember(updated);
            return new BankruptcyCycleResult.GraceEntered(fee, graceDeadline, fee);
        } else if (record.status() == BankruptcyStatus.GRACE) {
            Instant graceUntil = record.graceUntil() != null ? record.graceUntil() : now.plus(policy.graceDuration());
            if (!now.isBefore(graceUntil)) {
                IslandBankruptcyRecord updated = record.addDebt(fee, now).toLocked(now);
                remember(updated);
                return new BankruptcyCycleResult.LockoutApplied(fee, updated.debtMinorUnits());
            } else {
                IslandBankruptcyRecord updated = record.addDebt(fee, now);
                remember(updated);
                return new BankruptcyCycleResult.GraceExtended(fee, graceUntil, updated.debtMinorUnits());
            }
        } else {
            IslandBankruptcyRecord updated = record.addDebt(fee, now);
            remember(updated);
            return new BankruptcyCycleResult.LockoutApplied(fee, updated.debtMinorUnits());
        }
    }

    private void remember(IslandBankruptcyRecord record) {
        bankruptcyStoragePort.save(record);
        bankruptcyCache.put(record.islandId(), record);
    }

    public BankruptcyRemediationResult settleArrears(IslandId islandId, Instant now, ServerNodeId serverNodeId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(now, "now must not be null");
        Objects.requireNonNull(serverNodeId, "serverNodeId must not be null");

        IslandBankruptcyRecord record = getBankruptcyRecord(islandId, now);
        if (record.debtMinorUnits() == 0 && record.status() == BankruptcyStatus.SOLVENT) {
            return new BankruptcyRemediationResult.NotInArrears();
        }

        long debt = record.debtMinorUnits();
        Optional<IslandBank> optBank = bankPort.findBankByIslandId(islandId);
        long currentBalance = optBank.map(IslandBank::primaryBalanceMinorUnits).orElse(0L);

        if (currentBalance < debt) {
            return new BankruptcyRemediationResult.InsufficientFunds(debt, currentBalance);
        }

        long epoch = resolveAuthorityEpoch(islandId, serverNodeId);
        long expectedVersion = optBank.map(IslandBank::version).orElse(1L);
        UUID opId = UUID.randomUUID();
        String idempotencyKey = "settle-debt-" + opId;

        BankTransactionOutcome outcome = bankPort.executeTransaction(
                islandId,
                SYSTEM_UPKEEP_ACTOR,
                "PRIMARY",
                2,
                -debt,
                "Settlement of island upkeep arrears",
                serverNodeId.value(),
                epoch,
                expectedVersion,
                opId,
                idempotencyKey);

        if (outcome instanceof BankTransactionOutcome.Success success) {
            IslandBankruptcyRecord solvent = record.toSolvent(now);
            bankruptcyStoragePort.save(solvent);
            bankruptcyCache.put(islandId, solvent);
            return new BankruptcyRemediationResult.Settled(
                    debt, success.updatedBank().primaryBalanceMinorUnits());
        }

        if (outcome instanceof BankTransactionOutcome.InsufficientFunds shortfall) {
            return new BankruptcyRemediationResult.InsufficientFunds(debt, shortfall.currentBalance());
        }

        IslandBankruptcyRecord after = getBankruptcyRecord(islandId, now);
        if (after.debtMinorUnits() == 0 && after.status() == BankruptcyStatus.SOLVENT) {
            return new BankruptcyRemediationResult.NotInArrears();
        }
        return new BankruptcyRemediationResult.PaymentRefused(debt, String.valueOf(outcome));
    }

    public boolean isIslandLocked(IslandId islandId, Instant now) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(now, "now must not be null");
        IslandBankruptcyRecord cached = bankruptcyCache.get(islandId);
        if (cached != null) {
            if (cached.status() == BankruptcyStatus.SOLVENT) {
                return false;
            }
            if (cached.status() == BankruptcyStatus.GRACE && cached.isLockoutActive(now)) {
                IslandBankruptcyRecord locked = cached.toLocked(now);
                bankruptcyCache.put(islandId, locked);
                bankruptcyStoragePort.save(locked);
                return true;
            }
            return cached.isLockoutActive(now);
        }
        return getBankruptcyRecord(islandId, now).isLockoutActive(now);
    }

    public IslandBankruptcyRecord getBankruptcyRecord(IslandId islandId, Instant now) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(now, "now must not be null");

        IslandBankruptcyRecord cached = bankruptcyCache.get(islandId);
        if (cached != null) {
            if (cached.status() == BankruptcyStatus.GRACE && cached.isLockoutActive(now)) {
                IslandBankruptcyRecord locked = cached.toLocked(now);
                bankruptcyCache.put(islandId, locked);
                bankruptcyStoragePort.save(locked);
                return locked;
            }
            return cached;
        }

        Optional<IslandBankruptcyRecord> optRecord = bankruptcyStoragePort.findByIslandId(islandId);
        if (optRecord.isEmpty()) {
            IslandBankruptcyRecord solvent = IslandBankruptcyRecord.solvent(islandId, now);
            bankruptcyCache.put(islandId, solvent);
            return solvent;
        }

        IslandBankruptcyRecord record = optRecord.get();
        if (record.status() == BankruptcyStatus.GRACE && record.isLockoutActive(now)) {
            IslandBankruptcyRecord locked = record.toLocked(now);
            bankruptcyCache.put(islandId, locked);
            bankruptcyStoragePort.save(locked);
            return locked;
        }

        bankruptcyCache.put(islandId, record);
        return record;
    }

    public List<IslandBankruptcyRecord> getActiveBankruptcies() {
        return bankruptcyStoragePort.findAllBankruptcies();
    }

    public void forgetIsland(IslandId islandId) {
        deleteIslandBankruptcy(islandId);
    }

    public int islandsHeldInMemory() {
        return bankruptcyCache.size();
    }

    public void deleteIslandBankruptcy(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        bankruptcyStoragePort.deleteByIslandId(islandId);
        bankruptcyCache.remove(islandId);
    }

    public IslandUpkeepPolicy policy() {
        return policySupplier.get();
    }

    private long resolveAuthorityEpoch(IslandId islandId, ServerNodeId serverNodeId) {
        return resolveAuthorityEpoch(authorityPort.findAuthority(islandId), islandId, serverNodeId);
    }

    private long resolveAuthorityEpoch(
            Optional<IslandAuthorityRecord> optAuth, IslandId islandId, ServerNodeId serverNodeId) {
        if (optAuth.isPresent()) {
            return optAuth.get().authorityEpoch();
        }
        IslandAuthorityOutcome outcome = authorityPort.acquireAuthority(islandId, serverNodeId, authorityLeaseSeconds);
        if (outcome instanceof IslandAuthorityOutcome.Success s) {
            return s.epoch();
        }
        return 1L;
    }
}
