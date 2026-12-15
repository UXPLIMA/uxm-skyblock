package com.uxplima.uxmskyblock.core.domain.vault;

import java.time.Instant;
import java.util.Arrays;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import org.jspecify.annotations.Nullable;

@SuppressWarnings({"ArrayRecordComponent", "NullAway", "NullablePrimitiveArray"})
public record VaultPage(
        IslandId islandId,
        int page,
        long pageVersion,
        long leaseEpoch,
        @Nullable VaultSessionId activeSessionId,
        byte[] contentsNbt,
        String lastModifiedBy,
        Instant updatedAt) {

    public VaultPage {
        Objects.requireNonNull(islandId, "islandId must not be null");
        if (page < 1) {
            throw new IllegalArgumentException("page must be >= 1: " + page);
        }
        if (pageVersion < 1) {
            throw new IllegalArgumentException("pageVersion must be >= 1: " + pageVersion);
        }
        if (leaseEpoch < 1) {
            throw new IllegalArgumentException("leaseEpoch must be >= 1: " + leaseEpoch);
        }
        Objects.requireNonNull(contentsNbt, "contentsNbt must not be null");
        Objects.requireNonNull(lastModifiedBy, "lastModifiedBy must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        contentsNbt = contentsNbt.clone();
    }

    public static VaultPage initial(IslandId islandId, int page, byte[] contentsNbt, String creator) {
        return new VaultPage(islandId, page, 1L, 1L, null, contentsNbt, creator, Instant.now());
    }

    @Override
    public byte[] contentsNbt() {
        return contentsNbt.clone();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof VaultPage that)) return false;
        return page == that.page
                && pageVersion == that.pageVersion
                && leaseEpoch == that.leaseEpoch
                && Objects.equals(islandId, that.islandId)
                && Objects.equals(activeSessionId, that.activeSessionId)
                && Arrays.equals(contentsNbt, that.contentsNbt)
                && Objects.equals(lastModifiedBy, that.lastModifiedBy)
                && Objects.equals(updatedAt, that.updatedAt);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(islandId, page, pageVersion, leaseEpoch, activeSessionId, lastModifiedBy, updatedAt);
        result = 31 * result + Arrays.hashCode(contentsNbt);
        return result;
    }
}
