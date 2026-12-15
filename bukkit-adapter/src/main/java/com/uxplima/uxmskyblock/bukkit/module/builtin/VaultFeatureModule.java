package com.uxplima.uxmskyblock.bukkit.module.builtin;

import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.bukkit.config.VaultConfiguration;
import com.uxplima.uxmskyblock.core.application.module.AbstractFeatureModule;
import com.uxplima.uxmskyblock.core.application.module.ModuleContext;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.application.vault.IslandVaultService;
import com.uxplima.uxmskyblock.core.domain.module.ModuleDescriptor;
import org.jspecify.annotations.Nullable;

public final class VaultFeatureModule extends AbstractFeatureModule {

    private static final Logger LOGGER = Logger.getLogger(VaultFeatureModule.class.getName());

    private final IslandVaultService vaultService;
    private final VaultConfiguration configuration;
    private final @Nullable SchedulerPort scheduler;

    private @Nullable AutoCloseable sweepTask;

    public VaultFeatureModule(IslandVaultService vaultService, VaultConfiguration configuration) {
        this(vaultService, configuration, null);
    }

    public VaultFeatureModule(
            IslandVaultService vaultService, VaultConfiguration configuration, @Nullable SchedulerPort scheduler) {
        super(new ModuleDescriptor(
                "vault",
                "1.0.0",
                List.of("core >= 1.0.0"),
                List.of(),
                List.of("island-vault", "vault-paged-inventory"),
                ">=1.0.0",
                false));
        this.vaultService = Objects.requireNonNull(vaultService, "vaultService must not be null");
        this.configuration = Objects.requireNonNull(configuration, "configuration must not be null");
        this.scheduler = scheduler;
    }

    @Override
    protected void onEnable(ModuleContext context) {
        context.registerService(IslandVaultService.class, vaultService);
        SchedulerPort port = this.scheduler;
        if (port != null) {
            this.sweepTask = port.repeatAsync(
                    this::sweep,
                    configuration.expiredSessionSweepInterval(),
                    configuration.expiredSessionSweepInterval());
        }
    }

    void sweep() {
        closeExpiredSessions();
        trimAuditLogs();
    }

    int closeExpiredSessions() {
        try {
            return vaultService.closeExpiredSessions();
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, e, () -> "Closing the expired vault sessions failed. The next sweep retries.");
            return 0;
        }
    }

    int trimAuditLogs() {
        try {
            int trimmed = vaultService.trimAuditLogs();
            if (trimmed > 0) {
                LOGGER.fine(() -> "Dropped " + trimmed + " vault audit entries the pages had outgrown.");
            }
            return trimmed;
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, e, () -> "Trimming the vault audit log failed. The next sweep retries.");
            return 0;
        }
    }

    @Override
    protected void onDisable() {
        AutoCloseable task = this.sweepTask;
        this.sweepTask = null;
        if (task == null) {
            return;
        }
        try {
            task.close();
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, e, () -> "Cancelling the vault sweep failed.");
        }
    }

    public VaultConfiguration configuration() {
        return configuration;
    }
}
