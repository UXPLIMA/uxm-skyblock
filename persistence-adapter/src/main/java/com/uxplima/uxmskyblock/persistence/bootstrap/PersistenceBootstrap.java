package com.uxplima.uxmskyblock.persistence.bootstrap;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;

import com.uxplima.uxmlib.storage.migration.MigrationRunner;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmskyblock.core.application.backup.BackupCatalogPort;
import com.uxplima.uxmskyblock.core.application.backup.DatabaseBackupPort;
import com.uxplima.uxmskyblock.core.application.bank.IslandBankPort;
import com.uxplima.uxmskyblock.core.application.economy.EconomySagaPort;
import com.uxplima.uxmskyblock.core.application.event.ConsumerInboxPort;
import com.uxplima.uxmskyblock.core.application.event.OutboxPort;
import com.uxplima.uxmskyblock.core.application.freeze.IslandAdminFreezePort;
import com.uxplima.uxmskyblock.core.application.gamemode.GameModeHierarchyStoragePort;
import com.uxplima.uxmskyblock.core.application.inventory.InventoryMutationJournalPort;
import com.uxplima.uxmskyblock.core.application.inventory.ProfileHandoffFinalizationPort;
import com.uxplima.uxmskyblock.core.application.inventory.ProfileInventoryCheckpointPort;
import com.uxplima.uxmskyblock.core.application.island.IslandAuthorityPort;
import com.uxplima.uxmskyblock.core.application.island.IslandMutationLock;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.application.profile.ProfileSwitchPort;
import com.uxplima.uxmskyblock.core.application.session.PlayerSessionAuthorityPort;
import com.uxplima.uxmskyblock.core.application.snapshot.RootRelationalSnapshotPort;
import com.uxplima.uxmskyblock.core.application.upgrade.IslandUpgradeStoragePort;
import com.uxplima.uxmskyblock.core.application.world.SpiralSlotPoolPort;
import com.uxplima.uxmskyblock.core.application.world.WorldGridAllocationPort;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.world.SpiralGridCoordinateAllocator;
import com.uxplima.uxmskyblock.persistence.backup.PlayerBackupCatalogAdapter;
import com.uxplima.uxmskyblock.persistence.backup.SqlDatabaseBackupAdapter;
import com.uxplima.uxmskyblock.persistence.bank.PlayerIslandBankAdapter;
import com.uxplima.uxmskyblock.persistence.economy.PlayerEconomySagaAdapter;
import com.uxplima.uxmskyblock.persistence.event.ConsumerInboxAdapter;
import com.uxplima.uxmskyblock.persistence.event.TransactionalOutboxAdapter;
import com.uxplima.uxmskyblock.persistence.gamemode.SqlGameModeHierarchyAdapter;
import com.uxplima.uxmskyblock.persistence.inventory.PlayerInventoryMutationJournalAdapter;
import com.uxplima.uxmskyblock.persistence.inventory.PlayerProfileHandoffFinalizationAdapter;
import com.uxplima.uxmskyblock.persistence.inventory.PlayerProfileInventoryAdapter;
import com.uxplima.uxmskyblock.persistence.island.PlayerIslandStorageAdapter;
import com.uxplima.uxmskyblock.persistence.migration.SkyblockMigrations;
import com.uxplima.uxmskyblock.persistence.profile.PlayerProfileSwitchAdapter;
import com.uxplima.uxmskyblock.persistence.session.PlayerSessionAuthorityAdapter;
import com.uxplima.uxmskyblock.persistence.snapshot.SqlRootRelationalSnapshotAdapter;
import com.uxplima.uxmskyblock.persistence.upgrade.CachingIslandUpgradeStorage;
import com.uxplima.uxmskyblock.persistence.upgrade.PlayerIslandUpgradeAdapter;
import com.uxplima.uxmskyblock.persistence.world.PlayerWorldGridAllocationAdapter;
import com.uxplima.uxmskyblock.persistence.world.SqlSpiralSlotPoolAdapter;

public final class PersistenceBootstrap extends FeatureAdapters implements AutoCloseable {

    private static final Duration UPGRADE_TIER_CACHE_TTL = Duration.ofMinutes(1);

    private final Database database;
    private final PlayerIslandStorageAdapter islandStorageAdapter;
    private final IslandMutationLock islandMutationLock = new IslandMutationLock();
    private final PlayerIslandBankAdapter islandBankAdapter;
    private final CachingIslandUpgradeStorage islandUpgradeAdapter;
    private final PlayerBackupCatalogAdapter backupCatalogAdapter;
    private final TransactionalOutboxAdapter outboxAdapter;
    private final ConsumerInboxAdapter consumerInboxAdapter;
    private final PlayerSessionAuthorityAdapter sessionAuthorityAdapter;
    private final PlayerProfileInventoryAdapter inventoryAdapter;
    private final com.uxplima.uxmskyblock.persistence.inventory.SqlCarriedStateAdapter carriedStateAdapter;
    private final PlayerInventoryMutationJournalAdapter mutationJournalAdapter;
    private final com.uxplima.uxmskyblock.persistence.inventory.PlayerTradeJournalAdapter tradeJournalAdapter;
    private final PlayerProfileHandoffFinalizationAdapter handoffFinalizationAdapter;
    private final PlayerProfileSwitchAdapter profileSwitchAdapter;
    private final com.uxplima.uxmskyblock.persistence.profile.SqlProfileTypeAdapter profileTypeAdapter;
    private final SqlSpiralSlotPoolAdapter spiralSlotPoolAdapter;
    private PlayerWorldGridAllocationAdapter worldGridAllocationAdapter;
    private final PlayerEconomySagaAdapter economySagaAdapter;
    private final SqlGameModeHierarchyAdapter gameModeHierarchyAdapter;
    private final SqlDatabaseBackupAdapter databaseBackupAdapter;
    private final SqlRootRelationalSnapshotAdapter rootRelationalSnapshotAdapter;
    private final com.uxplima.uxmskyblock.persistence.snapshot.SqlRestoreProgressAdapter restoreProgressAdapter;
    private final com.uxplima.uxmskyblock.persistence.lifecycle.SqlLifecycleOwedEffectsAdapter
            lifecycleOwedEffectsAdapter;
    private final com.uxplima.uxmskyblock.persistence.network.SqlClusterNodesAdapter clusterNodesAdapter;
    private final com.uxplima.uxmskyblock.persistence.session.SqlNetworkPresenceAdapter networkPresenceAdapter;
    private final com.uxplima.uxmskyblock.persistence.island.RootAuthorityAdapter rootAuthority;
    private final com.uxplima.uxmskyblock.persistence.recycle.SqlIslandRecycleStorageAdapter
            islandRecycleStorageAdapter;
    private final com.uxplima.uxmskyblock.persistence.recycle.SqlIslandFootprintAdapter islandFootprintAdapter;

    public PersistenceBootstrap(Database database) {
        Objects.requireNonNull(database, "database");
        MigrationRunner runner = new MigrationRunner(database);
        runner.apply(SkyblockMigrations.getMigrations(database.dialect()));
        super(database);
        this.database = database;

        this.islandStorageAdapter = new PlayerIslandStorageAdapter(database);
        this.islandBankAdapter = new PlayerIslandBankAdapter(database);
        this.islandUpgradeAdapter = new CachingIslandUpgradeStorage(
                new PlayerIslandUpgradeAdapter(database), UPGRADE_TIER_CACHE_TTL, Clock.systemUTC());
        this.backupCatalogAdapter = new PlayerBackupCatalogAdapter(database);
        this.outboxAdapter = new TransactionalOutboxAdapter(database);
        this.consumerInboxAdapter = new ConsumerInboxAdapter(database);
        this.sessionAuthorityAdapter = new PlayerSessionAuthorityAdapter(database);
        this.inventoryAdapter = new PlayerProfileInventoryAdapter(database);
        this.carriedStateAdapter = new com.uxplima.uxmskyblock.persistence.inventory.SqlCarriedStateAdapter(database);
        this.mutationJournalAdapter = new PlayerInventoryMutationJournalAdapter(database);
        this.tradeJournalAdapter =
                new com.uxplima.uxmskyblock.persistence.inventory.PlayerTradeJournalAdapter(database);
        this.handoffFinalizationAdapter = new PlayerProfileHandoffFinalizationAdapter(database);
        this.profileSwitchAdapter = new PlayerProfileSwitchAdapter(database);
        this.profileTypeAdapter = new com.uxplima.uxmskyblock.persistence.profile.SqlProfileTypeAdapter(database);
        this.spiralSlotPoolAdapter = new SqlSpiralSlotPoolAdapter(database);
        this.worldGridAllocationAdapter = new PlayerWorldGridAllocationAdapter(database, spiralSlotPoolAdapter);
        this.economySagaAdapter = new PlayerEconomySagaAdapter(database);
        this.gameModeHierarchyAdapter = new SqlGameModeHierarchyAdapter(database.dataSource());
        this.databaseBackupAdapter = new SqlDatabaseBackupAdapter(database);
        this.rootRelationalSnapshotAdapter = new SqlRootRelationalSnapshotAdapter(database.dataSource());
        this.restoreProgressAdapter =
                new com.uxplima.uxmskyblock.persistence.snapshot.SqlRestoreProgressAdapter(database.dataSource());
        this.lifecycleOwedEffectsAdapter =
                new com.uxplima.uxmskyblock.persistence.lifecycle.SqlLifecycleOwedEffectsAdapter(database.dataSource());
        this.clusterNodesAdapter = new com.uxplima.uxmskyblock.persistence.network.SqlClusterNodesAdapter(database);
        this.networkPresenceAdapter =
                new com.uxplima.uxmskyblock.persistence.session.SqlNetworkPresenceAdapter(database.dataSource());
        this.rootAuthority = new com.uxplima.uxmskyblock.persistence.island.RootAuthorityAdapter(database);
        this.islandRecycleStorageAdapter =
                new com.uxplima.uxmskyblock.persistence.recycle.SqlIslandRecycleStorageAdapter(database);
        this.islandFootprintAdapter =
                new com.uxplima.uxmskyblock.persistence.recycle.SqlIslandFootprintAdapter(database);
    }

    public void enforceDurability(com.uxplima.uxmskyblock.persistence.sql.DurabilityCheck.Profile profile) {
        com.uxplima.uxmskyblock.persistence.sql.DurabilityCheck.enforce(database, profile);
    }

    public static PersistenceBootstrap createSqlite(Path databaseFile) {
        Objects.requireNonNull(databaseFile, "databaseFile");
        Database db = Database.builder()
                .sqlite(databaseFile)
                .synchronous(com.uxplima.uxmlib.storage.sql.DatabaseBuilder.Synchronous.FULL)
                .foreignKeys(true)
                .build();
        return new PersistenceBootstrap(db);
    }

    public static PersistenceBootstrap createSqliteInMemory() {
        Database db = Database.builder().sqliteInMemory().foreignKeys(true).build();
        return new PersistenceBootstrap(db);
    }

    public static PersistenceBootstrap createRemote(String jdbcUrl, String username, String password, int maxPoolSize) {
        Objects.requireNonNull(jdbcUrl, "jdbcUrl must not be null");
        var unused = com.uxplima.uxmskyblock.persistence.sql.JdbcDrivers.register(jdbcUrl);
        com.uxplima.uxmlib.storage.sql.DatabaseBuilder builder =
                Database.builder().jdbcUrl(jdbcUrl);
        if (username != null && !username.isBlank()) {
            builder.username(username);
        }
        if (password != null && !password.isBlank()) {
            builder.password(password);
        }
        if (maxPoolSize > 0) {
            builder.maxPoolSize(maxPoolSize);
        }
        return new PersistenceBootstrap(builder.build());
    }

    public IslandStoragePort islandStoragePort() {
        return islandStorageAdapter;
    }

    public IslandMutationLock islandMutationLock() {
        return islandMutationLock;
    }

    public IslandAuthorityPort islandAuthorityPort() {
        return islandStorageAdapter;
    }

    public IslandAdminFreezePort islandAdminFreezePort() {
        return islandStorageAdapter;
    }

    public IslandBankPort islandBankPort() {
        return islandBankAdapter;
    }

    public IslandUpgradeStoragePort islandUpgradeStoragePort() {
        return islandUpgradeAdapter;
    }

    public BackupCatalogPort backupCatalogPort() {
        return backupCatalogAdapter;
    }

    public OutboxPort outboxPort() {
        return outboxAdapter;
    }

    public ConsumerInboxPort consumerInboxPort() {
        return consumerInboxAdapter;
    }

    public PlayerSessionAuthorityPort sessionAuthorityPort() {
        return sessionAuthorityAdapter;
    }

    public ProfileInventoryCheckpointPort inventoryPort() {
        return inventoryAdapter;
    }

    public com.uxplima.uxmskyblock.core.application.inventory.CarriedStatePort carriedStatePort() {
        return carriedStateAdapter;
    }

    public InventoryMutationJournalPort mutationJournalPort() {
        return mutationJournalAdapter;
    }

    public com.uxplima.uxmskyblock.core.application.trade.TradeJournalPort tradeJournalPort() {
        return tradeJournalAdapter;
    }

    public ProfileHandoffFinalizationPort handoffFinalizationPort() {
        return handoffFinalizationAdapter;
    }

    public ProfileSwitchPort profileSwitchPort() {
        return profileSwitchAdapter;
    }

    public com.uxplima.uxmskyblock.core.application.profile.ProfileTypePort profileTypePort() {
        return profileTypeAdapter;
    }

    public SpiralSlotPoolPort spiralSlotPoolPort() {
        return spiralSlotPoolAdapter;
    }

    public WorldGridAllocationPort worldGridAllocationPort() {
        return worldGridAllocationAdapter;
    }

    public int useGridSpacing(int configured) {
        int spacing = worldGridAllocationAdapter.spacingInUse().orElse(configured);
        this.worldGridAllocationAdapter = new PlayerWorldGridAllocationAdapter(
                database, new SpiralGridCoordinateAllocator(spacing), spiralSlotPoolAdapter);
        return spacing;
    }

    public SpiralGridCoordinateAllocator gridAllocator() {
        return worldGridAllocationAdapter.allocator();
    }

    public EconomySagaPort economySagaPort() {
        return economySagaAdapter;
    }

    public GameModeHierarchyStoragePort gameModeHierarchyStoragePort() {
        return gameModeHierarchyAdapter;
    }

    public boolean databaseAnswers() {
        try (java.sql.Connection connection = database.connection()) {
            return connection.isValid(2);
        } catch (java.sql.SQLException | RuntimeException refused) {
            return false;
        }
    }

    public DatabaseBackupPort databaseBackupPort() {
        return databaseBackupAdapter;
    }

    public RootRelationalSnapshotPort rootRelationalSnapshotPort() {
        return rootRelationalSnapshotAdapter;
    }

    public com.uxplima.uxmskyblock.core.application.session.NetworkPresencePort networkPresencePort() {
        return networkPresenceAdapter;
    }

    public com.uxplima.uxmskyblock.core.application.gamemode.RootAuthorityPort rootAuthorityPort() {
        return rootAuthority;
    }

    public com.uxplima.uxmskyblock.core.application.chunkblock.ChunkTerritoryPort chunkTerritoryPort(String dimension) {
        return new com.uxplima.uxmskyblock.persistence.chunkblock.SqlChunkTerritoryAdapter(
                database.dataSource(), dimension);
    }

    public com.uxplima.uxmskyblock.core.application.chunkblock.ChunkPaymentPort chunkPaymentPort(String dimension) {
        return new com.uxplima.uxmskyblock.persistence.chunkblock.SqlChunkPaymentAdapter(database, dimension);
    }

    public com.uxplima.uxmskyblock.core.application.network.ClusterNodesPort clusterNodesPort() {
        return clusterNodesAdapter;
    }

    public com.uxplima.uxmskyblock.core.application.lifecycle.LifecycleOwedEffectsPort lifecycleOwedEffectsPort() {
        return lifecycleOwedEffectsAdapter;
    }

    public com.uxplima.uxmskyblock.core.application.snapshot.RestoreProgressPort restoreProgressPort() {
        return restoreProgressAdapter;
    }

    public com.uxplima.uxmskyblock.core.application.recycle.IslandRecycleOperationPort islandRecycleOperationPort() {
        return islandRecycleStorageAdapter;
    }

    public com.uxplima.uxmskyblock.core.application.recycle.IslandFootprintPort islandFootprintPort() {
        return islandFootprintAdapter;
    }

    public void registerProfile(PlayerUuid playerUuid, ProfileId profileId) {
        Objects.requireNonNull(playerUuid, "playerUuid");
        Objects.requireNonNull(profileId, "profileId");
        try (java.sql.Connection conn = database.connection();
                java.sql.PreparedStatement account =
                        conn.prepareStatement("INSERT INTO player_accounts (player_uuid) SELECT ? WHERE NOT EXISTS"
                                + " (SELECT 1 FROM player_accounts WHERE player_uuid = ?)");
                java.sql.PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO player_profiles (profile_id, player_uuid, profile_type) VALUES (?, ?, 'CLASSIC')")) {
            account.setString(1, playerUuid.value().toString());
            account.setString(2, playerUuid.value().toString());
            account.executeUpdate();
            ps.setString(1, profileId.value().toString());
            ps.setString(2, playerUuid.value().toString());
            ps.executeUpdate();
        } catch (java.sql.SQLException e) {
            throw new RuntimeException("Failed to register profile", e);
        }
    }

    @Override
    public void close() {
        if (!database.isClosed()) {
            database.close();
        }
    }
}
