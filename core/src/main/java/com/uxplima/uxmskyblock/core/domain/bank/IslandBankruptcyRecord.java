package com.uxplima.uxmskyblock.core.domain.bank;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import org.jspecify.annotations.Nullable;

public record IslandBankruptcyRecord(
        IslandId islandId,
        BankruptcyStatus status,
        long debtMinorUnits,
        @Nullable Instant graceUntil,
        Instant updatedAt,
        long upkeepPeriod) {

    public static final long NO_PERIOD = -1L;

    public IslandBankruptcyRecord {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        if (debtMinorUnits < 0) {
            throw new IllegalArgumentException("debtMinorUnits cannot be negative: " + debtMinorUnits);
        }
    }

    public IslandBankruptcyRecord(
            IslandId islandId,
            BankruptcyStatus status,
            long debtMinorUnits,
            @Nullable Instant graceUntil,
            Instant updatedAt) {
        this(islandId, status, debtMinorUnits, graceUntil, updatedAt, NO_PERIOD);
    }

    public IslandBankruptcyRecord chargedFor(long period) {
        return new IslandBankruptcyRecord(islandId, status, debtMinorUnits, graceUntil, updatedAt, period);
    }

    public boolean charged(long period) {
        return upkeepPeriod >= period;
    }

    public static IslandBankruptcyRecord solvent(IslandId islandId, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return new IslandBankruptcyRecord(islandId, BankruptcyStatus.SOLVENT, 0L, null, now);
    }

    public boolean isLockoutActive(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        if (status == BankruptcyStatus.LOCKED) {
            return true;
        }
        if (status == BankruptcyStatus.GRACE) {
            return graceUntil != null && !now.isBefore(graceUntil);
        }
        return false;
    }

    public boolean isGraceActive(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return status == BankruptcyStatus.GRACE && graceUntil != null && now.isBefore(graceUntil);
    }

    public Optional<Duration> remainingGrace(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        if (!isGraceActive(now) || graceUntil == null) {
            return Optional.empty();
        }
        return Optional.of(Duration.between(now, graceUntil));
    }

    public IslandBankruptcyRecord toGrace(long totalDebtMinorUnits, Instant graceDeadline, Instant now) {
        Objects.requireNonNull(graceDeadline, "graceDeadline must not be null");
        Objects.requireNonNull(now, "now must not be null");
        return new IslandBankruptcyRecord(
                islandId, BankruptcyStatus.GRACE, totalDebtMinorUnits, graceDeadline, now, upkeepPeriod);
    }

    public IslandBankruptcyRecord toLocked(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return new IslandBankruptcyRecord(islandId, BankruptcyStatus.LOCKED, debtMinorUnits, null, now, upkeepPeriod);
    }

    public IslandBankruptcyRecord addDebt(long additionalDebtMinorUnits, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        if (additionalDebtMinorUnits < 0) {
            throw new IllegalArgumentException("additionalDebtMinorUnits cannot be negative");
        }
        return new IslandBankruptcyRecord(
                islandId, status, debtMinorUnits + additionalDebtMinorUnits, graceUntil, now, upkeepPeriod);
    }

    public IslandBankruptcyRecord toSolvent(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return new IslandBankruptcyRecord(islandId, BankruptcyStatus.SOLVENT, 0L, null, now, upkeepPeriod);
    }
}
