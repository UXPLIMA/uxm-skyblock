package com.uxplima.uxmskyblock.core.application.profile;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.profile.ProfileType;

public final class ProfileTypes {

    private final ProfileTypePort port;
    private final ConcurrentMap<ProfileId, ProfileType> known = new ConcurrentHashMap<>();

    public ProfileTypes(ProfileTypePort port) {
        this.port = Objects.requireNonNull(port, "port must not be null");
    }

    public ProfileType of(ProfileId profileId) {
        Objects.requireNonNull(profileId, "profileId must not be null");
        return known.computeIfAbsent(profileId, port::typeOf);
    }

    public java.util.Optional<ProfileType> known(ProfileId profileId) {
        Objects.requireNonNull(profileId, "profileId must not be null");
        return java.util.Optional.ofNullable(known.get(profileId));
    }

    public void forget(ProfileId profileId) {
        Objects.requireNonNull(profileId, "profileId must not be null");
        known.remove(profileId);
    }

    public int held() {
        return known.size();
    }
}
