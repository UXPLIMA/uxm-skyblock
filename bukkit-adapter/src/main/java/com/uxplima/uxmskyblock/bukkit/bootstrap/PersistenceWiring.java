package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.net.URI;
import java.nio.file.Path;
import java.util.Objects;

import com.uxplima.uxmlib.storage.sql.Backend;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import com.uxplima.uxmskyblock.core.application.storage.ObjectStoragePort;
import com.uxplima.uxmskyblock.core.domain.storage.ProviderVerificationStatus;
import com.uxplima.uxmskyblock.core.domain.storage.S3AddressingMode;
import com.uxplima.uxmskyblock.core.domain.storage.S3Credentials;
import com.uxplima.uxmskyblock.core.domain.storage.S3ProviderTarget;
import com.uxplima.uxmskyblock.core.domain.storage.S3StorageConfiguration;
import com.uxplima.uxmskyblock.core.domain.storage.StorageBucket;
import com.uxplima.uxmskyblock.core.domain.world.SpiralGridCoordinateAllocator;
import com.uxplima.uxmskyblock.persistence.bootstrap.PersistenceBootstrap;
import com.uxplima.uxmskyblock.persistence.sql.SqlDeadlines;
import com.uxplima.uxmskyblock.persistence.storage.LocalFilesystemStorageAdapter;
import com.uxplima.uxmskyblock.persistence.storage.s3.S3ObjectStorageAdapter;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.ConfigurationNode;

public final class PersistenceWiring implements AutoCloseable {

    static final String DATABASE_FILE = "skyblock.db";

    public static final String ISLAND_BACKUPS = "data/island-backups";

    public static final String DEFAULT_BACKUP_BUCKET = "uxmskyblock-backups";

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(PersistenceWiring.class.getName());

    private final PersistenceBootstrap persistenceBootstrap;
    private final ObjectStoragePort objectStoragePort;
    private final StorageBucket backupBucket;

    public PersistenceWiring(
            PersistenceBootstrap persistenceBootstrap,
            ObjectStoragePort objectStoragePort,
            StorageBucket backupBucket) {
        this.persistenceBootstrap =
                Objects.requireNonNull(persistenceBootstrap, "persistenceBootstrap must not be null");
        this.objectStoragePort = Objects.requireNonNull(objectStoragePort, "objectStoragePort must not be null");
        this.backupBucket = Objects.requireNonNull(backupBucket, "backupBucket must not be null");
    }

    public PersistenceWiring(PersistenceBootstrap persistenceBootstrap, ObjectStoragePort objectStoragePort) {
        this(persistenceBootstrap, objectStoragePort, new StorageBucket(DEFAULT_BACKUP_BUCKET));
    }

    public PersistenceWiring(PersistenceBootstrap persistenceBootstrap) {
        this(persistenceBootstrap, new LocalFilesystemStorageAdapter(Path.of(ISLAND_BACKUPS)));
    }

    public StorageBucket backupBucket() {
        return backupBucket;
    }

    static int useGridSpacing(PersistenceBootstrap persistence, @Nullable ConfigurationNode rootNode) {
        int configured = SpiralGridCoordinateAllocator.DEFAULT_GRID_SPACING;
        if (rootNode != null) {
            int written = rootNode.node("grid", "spacing").getInt(configured);
            if (written > 0) {
                configured = written;
            } else {
                LOGGER.warning("grid.spacing must be a positive number of blocks, not " + written
                        + ". Islands are placed " + configured + " blocks apart.");
            }
        }
        int inForce = persistence.useGridSpacing(configured);
        if (inForce != configured) {
            LOGGER.warning("grid.spacing is " + configured + ", but the islands already placed stand "
                    + inForce + " blocks apart. New islands are placed " + inForce
                    + " blocks apart too, because at any other spacing one would land inside an old one.");
        }
        return inForce;
    }

    static String withDeadlines(String jdbcUrl, @Nullable ConfigurationNode rootNode) {
        return SqlDeadlines.apply(
                jdbcUrl,
                durationAt(rootNode, "lock-timeout", SqlDeadlines.DEFAULT_LOCK_TIMEOUT),
                durationAt(rootNode, "idle-transaction-timeout", SqlDeadlines.DEFAULT_IDLE_IN_TRANSACTION));
    }

    private static java.time.Duration durationAt(
            @Nullable ConfigurationNode rootNode, String key, java.time.Duration fallback) {
        String raw = rootNode == null ? null : rootNode.node("storage", key).getString();
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            java.time.Duration parsed = com.uxplima.uxmlib.common.Durations.parse(raw.strip());
            if (!parsed.isNegative() && !parsed.isZero()) {
                return parsed;
            }
        } catch (RuntimeException unreadable) {
            // ignored
        }
        LOGGER.warning("storage." + key + " '" + raw + "' is not a positive duration, so " + fallback.toMillis()
                + "ms is used.");
        return fallback;
    }

    public static PersistenceWiring resolve(@Nullable ConfigurationNode rootNode, Path dataDir) {
        PersistenceBootstrap persistenceBootstrap;
        String envJdbc = System.getProperty("skyblock.jdbc.url", System.getenv("SKYBLOCK_JDBC_URL"));
        String envUser = System.getProperty("skyblock.db.user", System.getenv("SKYBLOCK_DB_USER"));
        String envPass = System.getProperty("skyblock.db.password", System.getenv("SKYBLOCK_DB_PASSWORD"));

        if (envJdbc != null && !envJdbc.isBlank()) {
            persistenceBootstrap =
                    PersistenceBootstrap.createRemote(withDeadlines(envJdbc.trim(), rootNode), envUser, envPass, 10);
        } else {
            StorageSettings storage = storageSettings(rootNode);
            if (storage.backend().isFile()) {
                persistenceBootstrap = PersistenceBootstrap.createSqlite(storage.sqliteFile(dataDir));
            } else {
                persistenceBootstrap = PersistenceBootstrap.createRemote(
                        withDeadlines(storage.jdbcUrl(dataDir), rootNode),
                        storage.username(),
                        storage.password(),
                        storage.poolSize());
            }
        }

        persistenceBootstrap.enforceDurability(com.uxplima.uxmskyblock.persistence.sql.DurabilityCheck.Profile.parse(
                rootNode != null
                        ? rootNode.node("storage", "durability-profile").getString()
                        : null));

        useGridSpacing(persistenceBootstrap, rootNode);

        String configuredBucket = rootNode != null
                ? rootNode.node("island-backups", "s3", "bucket").getString()
                : null;
        if (configuredBucket == null || configuredBucket.isBlank()) {
            configuredBucket = System.getProperty("skyblock.s3.bucket", System.getenv("SKYBLOCK_S3_BUCKET"));
        }
        if (configuredBucket == null || configuredBucket.isBlank()) {
            configuredBucket = DEFAULT_BACKUP_BUCKET;
        }
        StorageBucket backupBucket = new StorageBucket(configuredBucket);

        ObjectStoragePort objectStorage;
        String storageType = null;
        if (rootNode != null) {
            storageType = rootNode.node("island-backups", "type").getString();
        }
        if (storageType == null || storageType.isBlank()) {
            storageType = System.getProperty("skyblock.storage.type", System.getenv("SKYBLOCK_STORAGE_TYPE"));
        }

        if ("s3".equalsIgnoreCase(storageType) || "r2".equalsIgnoreCase(storageType)) {
            objectStorage = s3Storage(rootNode, backupBucket);
        } else if ("mirrored".equalsIgnoreCase(storageType)) {
            objectStorage = new com.uxplima.uxmskyblock.core.application.storage.MirroredObjectStorage(
                    java.util.List.of(localStorage(rootNode, dataDir), s3Storage(rootNode, backupBucket)));
        } else {
            objectStorage = localStorage(rootNode, dataDir);
        }

        return new PersistenceWiring(persistenceBootstrap, objectStorage, backupBucket);
    }

    private static ObjectStoragePort s3Storage(@Nullable ConfigurationNode rootNode, StorageBucket backupBucket) {
        String endpointStr = rootNode != null
                ? rootNode.node("island-backups", "s3", "endpoint").getString()
                : null;
        if (endpointStr == null || endpointStr.isBlank()) {
            endpointStr = System.getProperty("skyblock.s3.endpoint", System.getenv("SKYBLOCK_S3_ENDPOINT"));
        }
        if (endpointStr == null || endpointStr.isBlank()) {
            endpointStr = "https://s3.amazonaws.com";
        }

        String region = rootNode != null
                ? rootNode.node("island-backups", "s3", "region").getString()
                : null;
        if (region == null || region.isBlank()) {
            region = System.getProperty("skyblock.s3.region", System.getenv("SKYBLOCK_S3_REGION"));
        }
        if (region == null || region.isBlank()) {
            region = "us-east-1";
        }

        String accessKey = rootNode != null
                ? rootNode.node("island-backups", "s3", "access-key").getString()
                : null;
        if (accessKey == null || accessKey.isBlank()) {
            accessKey = System.getProperty("skyblock.s3.access.key", System.getenv("SKYBLOCK_S3_ACCESS_KEY"));
        }
        if (accessKey == null || accessKey.isBlank()) {
            accessKey = "anonymous";
        }

        String secretKey = rootNode != null
                ? rootNode.node("island-backups", "s3", "secret-key").getString()
                : null;
        if (secretKey == null || secretKey.isBlank()) {
            secretKey = System.getProperty("skyblock.s3.secret.key", System.getenv("SKYBLOCK_S3_SECRET_KEY"));
        }
        if (secretKey == null || secretKey.isBlank()) {
            secretKey = "anonymous";
        }

        String sessionToken = rootNode != null
                ? rootNode.node("island-backups", "s3", "session-token").getString()
                : null;
        if (sessionToken == null || sessionToken.isBlank()) {
            sessionToken = System.getProperty("skyblock.s3.session.token", System.getenv("SKYBLOCK_S3_SESSION_TOKEN"));
        }
        if (sessionToken != null && sessionToken.isBlank()) {
            sessionToken = null;
        }

        S3Credentials credentials = S3Credentials.of(accessKey, secretKey, sessionToken);

        String rawAddressing = rootNode != null
                ? rootNode.node("island-backups", "s3", "addressing-mode").getString("PATH_STYLE")
                : "PATH_STYLE";
        S3AddressingMode addressingMode = "VIRTUAL_HOSTED".equalsIgnoreCase(rawAddressing)
                ? S3AddressingMode.VIRTUAL_HOSTED
                : S3AddressingMode.PATH_STYLE;

        String rawTarget = rootNode != null
                ? rootNode.node("island-backups", "s3", "provider-target").getString("GENERIC_S3")
                : "GENERIC_S3";
        S3ProviderTarget providerTarget = "AWS".equalsIgnoreCase(rawTarget) || "AWS_S3".equalsIgnoreCase(rawTarget)
                ? S3ProviderTarget.AWS_S3
                : ("CLOUDFLARE_R2".equalsIgnoreCase(rawTarget) || "R2".equalsIgnoreCase(rawTarget)
                        ? S3ProviderTarget.CLOUDFLARE_R2
                        : S3ProviderTarget.GENERIC_S3);

        S3StorageConfiguration s3Config = new S3StorageConfiguration(
                URI.create(endpointStr),
                region,
                backupBucket,
                credentials,
                addressingMode,
                providerTarget,
                null,
                S3StorageConfiguration.DEFAULT_MULTIPART_THRESHOLD,
                S3StorageConfiguration.DEFAULT_PART_SIZE,
                S3StorageConfiguration.DEFAULT_MAX_RETRIES,
                false,
                ProviderVerificationStatus.EMULATOR_VERIFIED);

        return new S3ObjectStorageAdapter(s3Config);
    }

    private static ObjectStoragePort localStorage(@Nullable ConfigurationNode rootNode, Path dataDir) {
        String localPathStr =
                rootNode != null ? rootNode.node("island-backups", "local-path").getString() : null;
        Path backupDir = (localPathStr != null && !localPathStr.isBlank())
                ? dataDir.resolve(localPathStr.trim())
                : dataDir.resolve(ISLAND_BACKUPS);
        return new LocalFilesystemStorageAdapter(backupDir);
    }

    static StorageSettings storageSettings(@Nullable ConfigurationNode rootNode) {
        ConfigurationNode node = rootNode == null ? null : rootNode.node("storage");
        Backend backend =
                Backend.named(node == null ? "sqlite" : node.node("type").getString("sqlite"));
        int port = node == null ? 0 : node.node("port").getInt(0);
        return new StorageSettings(
                backend,
                node == null ? DATABASE_FILE : node.node("file").getString(DATABASE_FILE),
                node == null ? "localhost" : node.node("host").getString("localhost"),
                port == 0 ? backend.defaultPort() : port,
                node == null ? "minecraft" : node.node("database").getString("minecraft"),
                node == null ? "minecraft" : node.node("username").getString("minecraft"),
                node == null ? "" : node.node("password").getString(""),
                "",
                node == null ? 10 : node.node("pool-size").getInt(10),
                false);
    }

    public PersistenceBootstrap bootstrap() {
        return persistenceBootstrap;
    }

    public ObjectStoragePort objectStoragePort() {
        return objectStoragePort;
    }

    public ObjectStoragePort storagePort() {
        return objectStoragePort;
    }

    @Override
    @SuppressWarnings("EmptyCatch")
    public void close() {
        persistenceBootstrap.close();
        if (objectStoragePort instanceof AutoCloseable closeable) {
            try {
                closeable.close();
            } catch (Exception ignored) {
                // ignored
            }
        }
    }
}
