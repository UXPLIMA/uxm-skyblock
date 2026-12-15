package com.uxplima.uxmskyblock.core.application.mission;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.uxplima.uxmskyblock.core.domain.gamemode.GameModeType;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.mission.MissionBranch;
import com.uxplima.uxmskyblock.core.domain.mission.MissionDefinition;
import com.uxplima.uxmskyblock.core.domain.mission.MissionId;
import com.uxplima.uxmskyblock.core.domain.mission.MissionProgress;
import com.uxplima.uxmskyblock.core.domain.mission.MissionTriggerType;
import org.jspecify.annotations.Nullable;

public final class IslandMissionService {

    private final MissionAdvances advances = new MissionAdvances(this);

    final IslandMissionStoragePort storagePort;
    volatile @Nullable IslandMissionRewardPort rewardPort;

    volatile @Nullable Consumer<MissionFinished> finishedListener;

    final Map<MissionId, MissionDefinition> missionCatalog = new ConcurrentHashMap<>();

    private final Map<MissionId, MissionDefinition> lines = new ConcurrentHashMap<>();

    final Map<MissionId, MissionId> lineOf = new ConcurrentHashMap<>();

    private final Map<String, Map<MissionId, MissionProgress>> progressCache = new ConcurrentHashMap<>();
    final Map<String, DirtyProgressEntry> dirtyEntries = new ConcurrentHashMap<>();

    public record DirtyProgressEntry(IslandId islandId, ProfileId profileId, MissionProgress progress) {
        public DirtyProgressEntry {
            Objects.requireNonNull(islandId, "islandId must not be null");
            Objects.requireNonNull(profileId, "profileId must not be null");
            Objects.requireNonNull(progress, "progress must not be null");
        }
    }

    public IslandMissionService(IslandMissionStoragePort storagePort, @Nullable IslandMissionRewardPort rewardPort) {
        this.storagePort = Objects.requireNonNull(storagePort, "storagePort must not be null");
        this.rewardPort = rewardPort;
    }

    public IslandMissionService(IslandMissionStoragePort storagePort) {
        this(storagePort, null);
    }

    private volatile java.util.function.Function<IslandId, Optional<GameModeType>> modeOf = island -> Optional.empty();

    private final Map<IslandId, Optional<GameModeType>> modes = new ConcurrentHashMap<>();

    public void forgetIsland(IslandId islandId) {
        drawn.remove(islandId);
        Objects.requireNonNull(islandId, "islandId must not be null");
        modes.remove(islandId);
    }

    public void readModesWith(java.util.function.Function<IslandId, Optional<GameModeType>> reader) {
        this.modeOf = Objects.requireNonNull(reader, "reader must not be null");
        modes.clear();
    }

    public boolean offered(
            IslandId islandId, MissionDefinition def, Map<MissionId, MissionProgress> progress, Instant now) {
        MissionId whole = lineOf.get(def.id());
        if (whole != null) {
            MissionDefinition mission = missionCatalog.get(whole);
            return mission != null && offered(islandId, mission, progress, now);
        }
        if (!playable(islandId, def)) {
            return false;
        }
        if (def.repeat() == com.uxplima.uxmskyblock.core.domain.mission.MissionRepeat.DAILY
                && dailySlots > 0
                && !drawnFor(islandId, now).contains(def.id())) {
            return false;
        }
        if (def.after().isEmpty()) {
            return true;
        }
        MissionDefinition first = missionCatalog.get(def.after().get());
        MissionProgress done = progress.get(def.after().get());
        return first == null || (done != null && current(first, done, now).completed());
    }

    private boolean playable(IslandId islandId, MissionDefinition def) {
        if (def.modes().isEmpty()) {
            return true;
        }
        Optional<GameModeType> mode = modes.computeIfAbsent(islandId, island -> modeOf.apply(island));
        return mode.isPresent() && def.playedIn(mode.get());
    }

    private volatile int dailySlots;

    private final Map<IslandId, java.util.Map.Entry<Long, java.util.Set<MissionId>>> drawn = new ConcurrentHashMap<>();

    public void useDailySlots(int slots) {
        this.dailySlots = Math.max(0, slots);
        drawn.clear();
    }

    java.util.Set<MissionId> drawnFor(IslandId islandId, Instant now) {
        long day = now.atZone(resetZone).toLocalDate().toEpochDay();
        java.util.Map.Entry<Long, java.util.Set<MissionId>> today = drawn.get(islandId);
        if (today != null && today.getKey() == day) {
            return today.getValue();
        }
        java.util.Set<MissionId> picked = missionCatalog.values().stream()
                .filter(def -> def.repeat() == com.uxplima.uxmskyblock.core.domain.mission.MissionRepeat.DAILY)
                .filter(def -> playable(islandId, def))
                .map(MissionDefinition::id)
                .sorted(java.util.Comparator.comparingLong((MissionId id) -> java.util
                                .UUID
                                .nameUUIDFromBytes((islandId.value() + ":" + day + ":" + id.value())
                                        .getBytes(java.nio.charset.StandardCharsets.UTF_8))
                                .getMostSignificantBits())
                        .thenComparing(MissionId::value))
                .limit(dailySlots)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        drawn.put(islandId, java.util.Map.entry(day, picked));
        return picked;
    }

    public List<MissionDefinition> offeredMissions(IslandId islandId, ProfileId profileId, Instant now) {
        Map<MissionId, MissionProgress> progress = findAllProgress(islandId, profileId);
        return missionCatalog.values().stream()
                .filter(def -> offered(islandId, def, progress, now))
                .toList();
    }

    private volatile java.time.ZoneId resetZone = java.time.ZoneId.systemDefault();

    public void resetIn(java.time.ZoneId zone) {
        this.resetZone = Objects.requireNonNull(zone, "zone must not be null");
    }

    MissionProgress current(MissionDefinition def, MissionProgress progress, Instant now) {
        if (def.repeat() == com.uxplima.uxmskyblock.core.domain.mission.MissionRepeat.ONCE
                || !progress.updatedAt().isBefore(def.repeat().periodStart(now, resetZone))) {
            return progress;
        }
        return new MissionProgress(def.id(), 0L, false, null, now);
    }

    public Map<MissionId, MissionProgress> currentProgress(IslandId islandId, ProfileId profileId, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        Map<MissionId, MissionProgress> current = new java.util.HashMap<>();
        findAllProgress(islandId, profileId).forEach((id, progress) -> {
            MissionDefinition def = definitionOf(id);
            current.put(id, def == null ? progress : current(def, progress, now));
        });
        return Collections.unmodifiableMap(current);
    }

    public void registerMission(MissionDefinition definition) {
        Objects.requireNonNull(definition, "definition must not be null");
        missionCatalog.put(definition.id(), definition);
    }

    public void registerMissions(Collection<MissionDefinition> definitions) {
        Objects.requireNonNull(definitions, "definitions must not be null");
        for (MissionDefinition def : definitions) {
            registerMission(def);
        }
    }

    public void registerLines(
            MissionDefinition mission, List<com.uxplima.uxmskyblock.core.domain.mission.MissionLine> written) {
        Objects.requireNonNull(mission, "mission must not be null");
        Objects.requireNonNull(written, "written must not be null");
        if (mission.triggerType() != MissionTriggerType.LINES || written.size() != mission.requiredAmount()) {
            throw new IllegalArgumentException(
                    "A mission of lines counts LINES and needs as many as it has: " + mission.id());
        }
        for (int number = 1; number <= written.size(); number++) {
            com.uxplima.uxmskyblock.core.domain.mission.MissionLine line = written.get(number - 1);
            MissionId id = com.uxplima.uxmskyblock.core.domain.mission.MissionLine.idOf(mission.id(), number);
            lines.put(
                    id,
                    new MissionDefinition(
                            id,
                            mission.branch(),
                            mission.displayName(),
                            "",
                            line.triggerType(),
                            line.targetFilter(),
                            line.requiredAmount(),
                            com.uxplima.uxmskyblock.core.domain.mission.MissionReward.empty(),
                            mission.repeat(),
                            mission.modes(),
                            Optional.empty()));
            lineOf.put(id, mission.id());
        }
    }

    public List<MissionDefinition> linesOf(MissionId mission) {
        List<MissionDefinition> found = new ArrayList<>();
        for (int number = 1; ; number++) {
            MissionDefinition line =
                    lines.get(com.uxplima.uxmskyblock.core.domain.mission.MissionLine.idOf(mission, number));
            if (line == null) {
                return found;
            }
            found.add(line);
        }
    }

    private @Nullable MissionDefinition definitionOf(MissionId id) {
        MissionDefinition mission = missionCatalog.get(id);
        return mission != null ? mission : lines.get(id);
    }

    public Optional<MissionDefinition> findMission(MissionId missionId) {
        Objects.requireNonNull(missionId, "missionId must not be null");
        return Optional.ofNullable(missionCatalog.get(missionId));
    }

    public List<MissionDefinition> allMissions() {
        return List.copyOf(missionCatalog.values());
    }

    public List<MissionDefinition> missionsByBranch(MissionBranch branch) {
        Objects.requireNonNull(branch, "branch must not be null");
        List<MissionDefinition> result = new ArrayList<>();
        for (MissionDefinition def : missionCatalog.values()) {
            if (def.branch() == branch) {
                result.add(def);
            }
        }
        return Collections.unmodifiableList(result);
    }

    private String cacheKey(IslandId islandId, ProfileId profileId) {
        return islandId.value() + ":" + profileId.value();
    }

    public Map<MissionId, MissionProgress> findAllProgress(IslandId islandId, ProfileId profileId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(profileId, "profileId must not be null");
        String key = cacheKey(islandId, profileId);
        return progressCache.computeIfAbsent(key, k -> {
            Map<MissionId, MissionProgress> fromStorage = storagePort.findAllProgress(islandId, profileId);
            return new ConcurrentHashMap<>(fromStorage);
        });
    }

    public int countCompleted(IslandId islandId, ProfileId profileId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(profileId, "profileId must not be null");
        int completed = 0;
        for (MissionProgress progress : findAllProgress(islandId, profileId).values()) {
            if (lineOf.containsKey(progress.missionId())) {
                continue;
            }
            MissionDefinition def = missionCatalog.get(progress.missionId());
            if (progress.completed()
                    && (def == null
                            || def.repeat() == com.uxplima.uxmskyblock.core.domain.mission.MissionRepeat.ONCE)) {
                completed++;
            }
        }
        return completed;
    }

    public Optional<MissionProgress> findProgress(IslandId islandId, ProfileId profileId, MissionId missionId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(profileId, "profileId must not be null");
        Objects.requireNonNull(missionId, "missionId must not be null");

        Map<MissionId, MissionProgress> playerProgress = findAllProgress(islandId, profileId);
        MissionProgress existing = playerProgress.get(missionId);
        if (existing != null) {
            return Optional.of(existing);
        }
        Optional<MissionProgress> fromStorage = storagePort.findProgress(islandId, profileId, missionId);
        fromStorage.ifPresent(p -> playerProgress.put(missionId, p));
        return fromStorage;
    }

    List<MissionDefinition> countable() {
        List<MissionDefinition> all = new ArrayList<>(missionCatalog.values());
        all.addAll(lines.values());
        return all;
    }

    public record MissionSubmission(MissionProgress progress, long credited) {}

    public record MissionFinished(IslandId islandId, ProfileId profileId, MissionDefinition definition) {
        public MissionFinished {
            Objects.requireNonNull(islandId, "islandId must not be null");
            Objects.requireNonNull(profileId, "profileId must not be null");
            Objects.requireNonNull(definition, "definition must not be null");
        }
    }

    public void useRewards(@Nullable IslandMissionRewardPort rewards) {
        this.rewardPort = rewards;
    }

    public void setFinishedListener(@Nullable Consumer<MissionFinished> listener) {
        this.finishedListener = listener;
    }

    record Advance(MissionProgress progress, boolean finishedItNow, long credited) {}

    public int flushDirtyProgress() {
        if (dirtyEntries.isEmpty()) {
            return 0;
        }
        int count = 0;
        List<Map.Entry<String, DirtyProgressEntry>> snapshot = new ArrayList<>(dirtyEntries.entrySet());
        for (Map.Entry<String, DirtyProgressEntry> entry : snapshot) {
            if (dirtyEntries.remove(entry.getKey(), entry.getValue())) {
                DirtyProgressEntry val = entry.getValue();
                storagePort.saveProgress(val.islandId(), val.profileId(), val.progress());
                count++;
            }
        }
        return count;
    }

    public int flushFor(IslandId islandId, ProfileId profileId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(profileId, "profileId must not be null");
        String prefix = islandId.value() + ":" + profileId.value() + ":";
        int count = 0;
        List<Map.Entry<String, DirtyProgressEntry>> snapshot = new ArrayList<>(dirtyEntries.entrySet());
        for (Map.Entry<String, DirtyProgressEntry> entry : snapshot) {
            if (entry.getKey().startsWith(prefix)) {
                if (dirtyEntries.remove(entry.getKey(), entry.getValue())) {
                    DirtyProgressEntry val = entry.getValue();
                    storagePort.saveProgress(val.islandId(), val.profileId(), val.progress());
                    count++;
                }
            }
        }
        return count;
    }

    public int dirtyEntriesCount() {
        return dirtyEntries.size();
    }

    public void invalidate(IslandId islandId, ProfileId profileId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(profileId, "profileId must not be null");
        flushFor(islandId, profileId);
        progressCache.remove(cacheKey(islandId, profileId));
    }

    String dirtyKey(IslandId islandId, ProfileId profileId, MissionId missionId) {
        return islandId.value() + ":" + profileId.value() + ":" + missionId.value();
    }

    boolean matchesFilter(String filter, @Nullable String target) {
        if (filter.isEmpty() || filter.equals("*")) {
            return true;
        }
        if (target == null) {
            return false;
        }
        return filter.equalsIgnoreCase(target.trim());
    }

    public List<MissionProgress> handleTrigger(
            IslandId islandId,
            ProfileId profileId,
            MissionTriggerType triggerType,
            @Nullable String target,
            long amount,
            Instant now) {
        return advances.handleTrigger(islandId, profileId, triggerType, target, amount, now);
    }

    public List<MissionProgress> handleReach(
            IslandId islandId, ProfileId profileId, MissionTriggerType triggerType, long reached, Instant now) {
        return advances.handleReach(islandId, profileId, triggerType, reached, now);
    }

    public Optional<MissionSubmission> submitManualItems(
            IslandId islandId, ProfileId profileId, MissionId missionId, long amount, Instant now) {
        return advances.submitManualItems(islandId, profileId, missionId, amount, now);
    }

    public Optional<MissionProgress> submitManualItem(
            IslandId islandId, ProfileId profileId, MissionId missionId, long amount, Instant now) {
        return advances.submitManualItem(islandId, profileId, missionId, amount, now);
    }
}
