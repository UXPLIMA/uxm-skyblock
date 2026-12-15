package com.uxplima.uxmskyblock.core.application.cosmetic;

import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import org.jspecify.annotations.Nullable;

public interface ProfileCosmeticStoragePort {

    void grantCosmetic(ProfileId profileId, String cosmeticId, @Nullable String grantedBy);

    boolean hasCosmetic(ProfileId profileId, String cosmeticId);

    Set<String> getCosmetics(ProfileId profileId);
}
