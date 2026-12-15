package com.uxplima.uxmskyblock.bukkit.chat;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.application.chat.IslandOnlineMemberProvider;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;

public final class BukkitIslandOnlineMemberProvider implements IslandOnlineMemberProvider {

    private final Set<ProfileId> present = ConcurrentHashMap.newKeySet();

    public void arrived(ProfileId profileId) {
        present.add(Objects.requireNonNull(profileId, "profileId must not be null"));
    }

    public void left(ProfileId profileId) {
        present.remove(Objects.requireNonNull(profileId, "profileId must not be null"));
    }

    public int count() {
        return present.size();
    }

    @Override
    public Set<ProfileId> onlineAmong(Set<ProfileId> candidates) {
        Objects.requireNonNull(candidates, "candidates must not be null");
        Set<ProfileId> here = new HashSet<>();
        for (ProfileId candidate : candidates) {
            if (present.contains(candidate)) {
                here.add(candidate);
            }
        }
        return here;
    }
}
