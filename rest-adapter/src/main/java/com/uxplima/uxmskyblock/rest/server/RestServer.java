package com.uxplima.uxmskyblock.rest.server;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.application.bank.IslandBankService;
import com.uxplima.uxmskyblock.core.application.event.OutboxEventConsumer;
import com.uxplima.uxmskyblock.core.application.health.ServerHealthPort;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.application.leaderboard.IslandLeaderboardService;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.leaderboard.LeaderboardCategory;
import com.uxplima.uxmskyblock.core.domain.leaderboard.LeaderboardEntry;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import com.uxplima.uxmskyblock.rest.config.RestConfiguration;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.json.JavalinGson;
import org.jspecify.annotations.Nullable;

public final class RestServer implements AutoCloseable {

    private final BankDepositHandler deposits = new BankDepositHandler(this);

    private static final Logger LOGGER = Logger.getLogger(RestServer.class.getName());

    final RestConfiguration config;
    final ServerNodeId serverNodeId;
    private final IslandStoragePort islandStoragePort;
    final IslandBankService bankService;
    private final IslandLeaderboardService leaderboardService;
    private final @Nullable ServerHealthPort healthPort;
    private final LiveEventFeed liveEventFeed = new LiveEventFeed();
    private @Nullable Javalin app;

    public RestServer(
            RestConfiguration config,
            ServerNodeId serverNodeId,
            IslandStoragePort islandStoragePort,
            IslandBankService bankService,
            IslandLeaderboardService leaderboardService,
            @Nullable ServerHealthPort healthPort) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.serverNodeId = Objects.requireNonNull(serverNodeId, "serverNodeId must not be null");
        this.islandStoragePort = Objects.requireNonNull(islandStoragePort, "islandStoragePort must not be null");
        this.bankService = Objects.requireNonNull(bankService, "bankService must not be null");
        this.leaderboardService = Objects.requireNonNull(leaderboardService, "leaderboardService must not be null");
        this.healthPort = healthPort;
    }

    public synchronized void start() {
        if (app != null) {
            return;
        }

        app = Javalin.create(cfg -> {
            cfg.showJavalinBanner = false;
            cfg.jsonMapper(new JavalinGson());
        });

        app.before("/api/*", ctx -> {
            if (ctx.path().equals("/api/v1/health")) {
                return;
            }
            String authHeader = ctx.header("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                ctx.status(HttpStatus.UNAUTHORIZED).json(Map.of("error", "Missing or invalid Authorization header"));
                ctx.skipRemainingHandlers();
                return;
            }
            String token = authHeader.substring("Bearer ".length()).trim();
            if (!tokenMatches(token)) {
                ctx.status(HttpStatus.UNAUTHORIZED).json(Map.of("error", "Invalid bearer token"));
                ctx.skipRemainingHandlers();
            }
        });

        app.get("/api/v1/health", this::handleHealth);

        app.get("/api/v1/islands/{id}", this::handleGetIsland);

        app.get("/api/v1/islands/{id}/members", this::handleGetMembers);

        app.get("/api/v1/leaderboards/{metric}", this::handleGetLeaderboard);

        app.get("/api/v1/top/{metric}", this::handleGetLeaderboard);

        app.post("/api/v1/islands/{id}/bank/deposit", deposits::handleBankDeposit);

        app.ws("/api/v1/events", ws -> {
            ws.onConnect(ctx -> {
                if (!authorizeSocket(ctx)) {
                    ctx.closeSession(1008, "Missing or invalid bearer token.");
                    return;
                }
                if (!liveEventFeed.register(ctx)) {
                    ctx.closeSession(1013, "Too many viewers are already connected.");
                    return;
                }
                ctx.enableAutomaticPings();
                liveEventFeed.send(ctx, LiveEventFeed.helloFrame(serverNodeId.value()));
            });
            ws.onClose(liveEventFeed::unregister);
            ws.onError(ctx -> liveEventFeed.unregister(ctx));
        });

        app.start(config.host(), config.port());
        LOGGER.info(() -> "REST server started on " + config.host() + ":" + config.port());
    }

    private void handleHealth(Context ctx) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("nodeId", serverNodeId.value());
        body.put("timestamp", Instant.now().toString());
        if (healthPort != null) {
            double tps = healthPort.ticksPerSecond();
            if (!Double.isNaN(tps)) {
                body.put("ticksPerSecond", round(tps));
            }
            body.put("activeIslands", healthPort.activeIslandCount());
            body.put("cacheHitRatio", round(healthPort.spatialCacheHitRatio()));
        }
        ctx.status(HttpStatus.OK).json(body);
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private void handleGetIsland(Context ctx) {
        String rawId = ctx.pathParam("id");
        IslandId islandId;
        try {
            islandId = IslandId.of(UUID.fromString(rawId));
        } catch (IllegalArgumentException e) {
            ctx.status(HttpStatus.BAD_REQUEST).json(Map.of("error", "Invalid island UUID format"));
            return;
        }

        Optional<Island> optIsland = islandStoragePort.findIslandById(islandId);
        if (optIsland.isEmpty()) {
            ctx.status(HttpStatus.NOT_FOUND).json(Map.of("error", "Island not found"));
            return;
        }

        Island island = optIsland.get();
        ctx.status(HttpStatus.OK)
                .json(Map.of(
                        "islandId", island.id().value().toString(),
                        "ownerProfileId", island.ownerProfileId().value().toString(),
                        "memberCount", island.members().size(),
                        "createdAt", island.createdAt().toString()));
    }

    private void handleGetMembers(Context ctx) {
        String rawId = ctx.pathParam("id");
        IslandId islandId;
        try {
            islandId = IslandId.of(UUID.fromString(rawId));
        } catch (IllegalArgumentException e) {
            ctx.status(HttpStatus.BAD_REQUEST).json(Map.of("error", "Invalid island UUID format"));
            return;
        }

        Optional<Island> optIsland = islandStoragePort.findIslandById(islandId);
        if (optIsland.isEmpty()) {
            ctx.status(HttpStatus.NOT_FOUND).json(Map.of("error", "Island not found"));
            return;
        }

        Island island = optIsland.get();
        List<Map<String, Object>> memberList = island.members().entrySet().stream()
                .map(entry -> Map.<String, Object>of(
                        "profileId", entry.getKey().value().toString(),
                        "role", entry.getValue().role().id(),
                        "joinedAt", entry.getValue().joinedAt().toString()))
                .toList();

        ctx.status(HttpStatus.OK).json(memberList);
    }

    private void handleGetLeaderboard(Context ctx) {
        String metric = ctx.pathParam("metric");
        Optional<LeaderboardCategory> optCategory = resolveCategory(metric);
        if (optCategory.isEmpty()) {
            ctx.status(HttpStatus.BAD_REQUEST).json(Map.of("error", "Unknown leaderboard metric: " + metric));
            return;
        }
        LeaderboardCategory category = optCategory.get();

        int limit = ctx.queryParamAsClass("limit", Integer.class).getOrDefault(10);
        List<LeaderboardEntry> entries = leaderboardService.getTop(category, limit);
        List<Map<String, Object>> response = entries.stream()
                .map(entry -> Map.<String, Object>of(
                        "rank", entry.rank(),
                        "islandId", entry.islandId().value().toString(),
                        "islandName", entry.islandName(),
                        "score", entry.score(),
                        "formattedScore", entry.formattedScore()))
                .toList();

        ctx.status(HttpStatus.OK).json(response);
    }

    private static Optional<LeaderboardCategory> resolveCategory(String raw) {
        String name = raw.trim().toUpperCase(Locale.ROOT);
        String singular = name.endsWith("S") ? name.substring(0, name.length() - 1) : name;
        for (LeaderboardCategory category : LeaderboardCategory.values()) {
            if (category.name().equals(name) || category.name().equals(singular)) {
                return Optional.of(category);
            }
        }
        return Optional.empty();
    }

    private static final java.util.regex.Pattern UUID_V4_PATTERN = java.util.regex.Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$");
    private static final java.util.regex.Pattern ULID_PATTERN =
            java.util.regex.Pattern.compile("^[0123456789ABCDEFGHJKMNPQRSTVWXYZabcdefghjkmnpqrstvwxyz]{26}$");

    static boolean isValidIdempotencyKey(String key) {
        if (key == null) {
            return false;
        }
        return UUID_V4_PATTERN.matcher(key).matches()
                || ULID_PATTERN.matcher(key).matches();
    }

    public record IdempotentDepositRecord(
            IslandId islandId, long amount, String reason, HttpStatus status, Map<String, Object> responseBody) {}

    record RememberedDeposit(IdempotentDepositRecord record, Instant storedAt) {}

    final java.util.concurrent.ConcurrentMap<String, RememberedDeposit> idempotencyCache =
            new java.util.concurrent.ConcurrentHashMap<>();

    void rememberDeposit(String idempotencyKey, IdempotentDepositRecord record) {
        Instant now = Instant.now();
        idempotencyCache.put(idempotencyKey, new RememberedDeposit(record, now));
        deposits.pruneIdempotency(now);
    }

    void rememberDepositForTest(String idempotencyKey, IdempotentDepositRecord record) {
        rememberDeposit(idempotencyKey, record);
    }

    int idempotencyEntries() {
        return idempotencyCache.size();
    }

    private boolean authorizeSocket(io.javalin.websocket.WsContext ctx) {
        String header = ctx.header("Authorization");
        String token = header != null && header.startsWith("Bearer ")
                ? header.substring("Bearer ".length()).trim()
                : ctx.queryParam("token");
        return token != null && tokenMatches(token);
    }

    boolean tokenMatches(String presented) {
        byte[] presentedDigest = sha256(presented);
        byte[] expectedDigest = sha256(config.bearerToken());
        return MessageDigest.isEqual(presentedDigest, expectedDigest);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is missing from this runtime", impossible);
        }
    }

    public OutboxEventConsumer liveEventFeed() {
        return liveEventFeed;
    }

    public int liveEventViewers() {
        return liveEventFeed.viewerCount();
    }

    public int port() {
        return app != null ? app.port() : config.port();
    }

    @Override
    public synchronized void close() {
        liveEventFeed.closeAll();
        if (app != null) {
            app.stop();
            app = null;
        }
    }
}
