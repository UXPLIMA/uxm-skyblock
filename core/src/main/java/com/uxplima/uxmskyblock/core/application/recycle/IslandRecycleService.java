package com.uxplima.uxmskyblock.core.application.recycle;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.application.event.OutboxPort;
import com.uxplima.uxmskyblock.core.application.island.IslandCacheEviction;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.application.world.SpiralSlotPoolPort;
import com.uxplima.uxmskyblock.core.application.world.WorldGridAllocationPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.recycle.ResetChallenge;
import com.uxplima.uxmskyblock.core.domain.world.RecycledSlot;
import org.jspecify.annotations.Nullable;

public final class IslandRecycleService {

    private final RecycleRuns runs = new RecycleRuns(this);

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(IslandRecycleService.class.getName());

    public sealed interface RecycleResult {
        record Success(IslandId islandId, long slotIndex, String worldName, int gridX, int gridZ)
                implements RecycleResult {}

        record IslandNotFound(IslandId islandId) implements RecycleResult {}

        record NotOwner(IslandId islandId, ProfileId requester) implements RecycleResult {}

        record InvalidChallenge(String reason) implements RecycleResult {}

        record Failure(String reason) implements RecycleResult {}

        record AlreadyRunning(IslandId islandId) implements RecycleResult {}
    }

    private record ChallengeEntry(IslandId islandId, ResetChallenge challenge) {}

    public static final Duration DEFAULT_CHALLENGE_TTL = Duration.ofSeconds(60);

    final IslandStoragePort islandStoragePort;
    final WorldGridAllocationPort worldGridAllocationPort;
    final SpiralSlotPoolPort spiralSlotPoolPort;
    final @Nullable IslandVoidingPort voidingPort;
    final @Nullable IslandBackupPort backupPort;
    final @Nullable OutboxPort outboxPort;
    final @Nullable IslandRecycleOperationPort recycleOperationPort;
    final Clock clock;
    private final Duration challengeTtl;
    private final IslandCacheEviction cacheEviction;
    private final SecureRandom secureRandom;
    private final Map<ProfileId, ChallengeEntry> pendingChallenges = new ConcurrentHashMap<>();

    private final java.util.Set<IslandId> resetsInFlight = ConcurrentHashMap.newKeySet();

    volatile IslandWipeAreas wipeAreas = IslandWipeAreas.bordersOnly();

    public void useWipeAreas(IslandWipeAreas areas) {
        this.wipeAreas = java.util.Objects.requireNonNull(areas, "areas must not be null");
    }

    @FunctionalInterface
    public interface BeforeDelete {
        void run(Island island, boolean byItsOwner);
    }

    volatile BeforeDelete beforeDelete = (island, byItsOwner) -> {};

    public void useBeforeDelete(BeforeDelete step) {
        this.beforeDelete = java.util.Objects.requireNonNull(step, "step must not be null");
    }

    public IslandRecycleService(
            IslandStoragePort islandStoragePort,
            WorldGridAllocationPort worldGridAllocationPort,
            SpiralSlotPoolPort spiralSlotPoolPort,
            @Nullable IslandVoidingPort voidingPort,
            @Nullable IslandBackupPort backupPort,
            @Nullable OutboxPort outboxPort,
            @Nullable IslandRecycleOperationPort recycleOperationPort,
            Clock clock) {
        this(
                islandStoragePort,
                worldGridAllocationPort,
                spiralSlotPoolPort,
                voidingPort,
                backupPort,
                outboxPort,
                recycleOperationPort,
                clock,
                DEFAULT_CHALLENGE_TTL);
    }

    public IslandRecycleService(
            IslandStoragePort islandStoragePort,
            WorldGridAllocationPort worldGridAllocationPort,
            SpiralSlotPoolPort spiralSlotPoolPort,
            @Nullable IslandVoidingPort voidingPort,
            @Nullable IslandBackupPort backupPort,
            @Nullable OutboxPort outboxPort,
            @Nullable IslandRecycleOperationPort recycleOperationPort,
            Clock clock,
            Duration challengeTtl) {
        this(
                islandStoragePort,
                worldGridAllocationPort,
                spiralSlotPoolPort,
                voidingPort,
                backupPort,
                outboxPort,
                recycleOperationPort,
                clock,
                challengeTtl,
                new IslandCacheEviction());
    }

    public IslandRecycleService(
            IslandStoragePort islandStoragePort,
            WorldGridAllocationPort worldGridAllocationPort,
            SpiralSlotPoolPort spiralSlotPoolPort,
            @Nullable IslandVoidingPort voidingPort,
            @Nullable IslandBackupPort backupPort,
            @Nullable OutboxPort outboxPort,
            @Nullable IslandRecycleOperationPort recycleOperationPort,
            Clock clock,
            Duration challengeTtl,
            IslandCacheEviction cacheEviction) {
        this.cacheEviction = Objects.requireNonNull(cacheEviction, "cacheEviction must not be null");
        this.challengeTtl = Objects.requireNonNull(challengeTtl, "challengeTtl must not be null");
        this.islandStoragePort = Objects.requireNonNull(islandStoragePort, "islandStoragePort must not be null");
        this.worldGridAllocationPort =
                Objects.requireNonNull(worldGridAllocationPort, "worldGridAllocationPort must not be null");
        this.spiralSlotPoolPort = Objects.requireNonNull(spiralSlotPoolPort, "spiralSlotPoolPort must not be null");
        this.voidingPort = voidingPort;
        this.backupPort = backupPort;
        this.outboxPort = outboxPort;
        this.recycleOperationPort = recycleOperationPort;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.secureRandom = new SecureRandom();
    }

    public IslandRecycleService(
            IslandStoragePort islandStoragePort,
            WorldGridAllocationPort worldGridAllocationPort,
            SpiralSlotPoolPort spiralSlotPoolPort,
            @Nullable IslandVoidingPort voidingPort,
            @Nullable IslandBackupPort backupPort,
            @Nullable OutboxPort outboxPort,
            @Nullable IslandRecycleOperationPort recycleOperationPort) {
        this(
                islandStoragePort,
                worldGridAllocationPort,
                spiralSlotPoolPort,
                voidingPort,
                backupPort,
                outboxPort,
                recycleOperationPort,
                Clock.systemUTC());
    }

    public IslandRecycleService(
            IslandStoragePort islandStoragePort,
            WorldGridAllocationPort worldGridAllocationPort,
            SpiralSlotPoolPort spiralSlotPoolPort,
            @Nullable IslandVoidingPort voidingPort,
            @Nullable IslandBackupPort backupPort,
            @Nullable OutboxPort outboxPort,
            Clock clock) {
        this(
                islandStoragePort,
                worldGridAllocationPort,
                spiralSlotPoolPort,
                voidingPort,
                backupPort,
                outboxPort,
                null,
                clock);
    }

    public IslandRecycleService(
            IslandStoragePort islandStoragePort,
            WorldGridAllocationPort worldGridAllocationPort,
            SpiralSlotPoolPort spiralSlotPoolPort,
            @Nullable IslandVoidingPort voidingPort,
            @Nullable IslandBackupPort backupPort,
            @Nullable OutboxPort outboxPort) {
        this(
                islandStoragePort,
                worldGridAllocationPort,
                spiralSlotPoolPort,
                voidingPort,
                backupPort,
                outboxPort,
                null,
                Clock.systemUTC());
    }

    public ResetChallenge generateResetChallenge(ProfileId requesterProfileId, IslandId islandId) {
        Objects.requireNonNull(requesterProfileId, "requesterProfileId must not be null");
        Objects.requireNonNull(islandId, "islandId must not be null");

        int randomDigits = secureRandom.nextInt(10000);
        String code = String.format(Locale.ROOT, "%04d", randomDigits);
        Instant expiresAt = clock.instant().plus(challengeTtl);
        ResetChallenge challenge = new ResetChallenge(code, expiresAt);

        pendingChallenges.put(requesterProfileId, new ChallengeEntry(islandId, challenge));
        return challenge;
    }

    public boolean verifyResetChallenge(ProfileId requesterProfileId, @Nullable String code) {
        if (code == null) {
            return false;
        }
        ChallengeEntry entry = pendingChallenges.get(requesterProfileId);
        if (entry == null) {
            return false;
        }
        if (entry.challenge().isExpired(clock.instant())) {
            pendingChallenges.remove(requesterProfileId);
            return false;
        }
        return entry.challenge().code().equals(code.trim());
    }

    public void cancelResetChallenge(ProfileId requesterProfileId) {
        pendingChallenges.remove(requesterProfileId);
    }

    public CompletableFuture<RecycleResult> executeReset(
            ProfileId requester, IslandId islandId, @Nullable String verificationCode, boolean adminBypass) {
        Objects.requireNonNull(requester, "requester must not be null");
        Objects.requireNonNull(islandId, "islandId must not be null");

        Optional<Island> optIsland = islandStoragePort.findIslandById(islandId);
        if (optIsland.isEmpty()) {
            return CompletableFuture.completedFuture(new RecycleResult.IslandNotFound(islandId));
        }
        Island island = optIsland.get();

        if (!adminBypass) {
            if (!island.ownerProfileId().equals(requester)) {
                return CompletableFuture.completedFuture(new RecycleResult.NotOwner(islandId, requester));
            }
            if (!verifyResetChallenge(requester, verificationCode)) {
                return CompletableFuture.completedFuture(new RecycleResult.InvalidChallenge(
                        verificationCode == null ? "Confirmation required." : "Invalid or expired confirmation code."));
            }
            pendingChallenges.remove(requester);
        }

        if (!resetsInFlight.add(islandId)) {
            return CompletableFuture.completedFuture(new RecycleResult.AlreadyRunning(islandId));
        }
        try {
            return runs.runReset(island, islandId, !adminBypass)
                    .whenComplete((result, error) -> resetsInFlight.remove(islandId));
        } catch (RuntimeException e) {
            resetsInFlight.remove(islandId);
            throw e;
        }
    }

    void releaseSlotOnRecovery(long slotIndex) {
        Optional<RecycledSlot> slot = spiralSlotPoolPort.findBySlotIndex(slotIndex);
        if (slot.isEmpty()) {
            LOGGER.fine(() -> "Recovering a recycle that had no pool row for slot " + slotIndex
                    + ". There is nothing allocated to hand back.");
            return;
        }
        RecycledSlot held = slot.get();
        spiralSlotPoolPort.releaseSlot(held.slotIndex(), held.worldName(), held.gridX(), held.gridZ());
    }

    public RecycleResult executeResetSync(
            ProfileId requester, IslandId islandId, @Nullable String verificationCode, boolean adminBypass) {
        return executeReset(requester, islandId, verificationCode, adminBypass).join();
    }

    public void recoverIncompleteOperations() {
        runs.recoverIncompleteOperations();
    }

    void forgetEverywhere(IslandId islandId) {
        cacheEviction.forget(islandId);
    }
}
