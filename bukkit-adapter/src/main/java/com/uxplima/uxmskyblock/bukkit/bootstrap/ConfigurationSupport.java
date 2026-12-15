package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.uxplima.uxmskyblock.bukkit.config.LanguageConfiguration;
import com.uxplima.uxmskyblock.bukkit.i18n.MessageProvider;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.i18n.ThemeSource;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.CommentedConfigurationNode;

final class ConfigurationSupport {

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(ConfigurationSupport.class.getName());

    private ConfigurationSupport() {}

    static Messages buildMessages(@Nullable CommentedConfigurationNode rootNode, Path dataDir) {
        LanguageConfiguration language = LanguageConfiguration.load(rootNode);
        MessageProvider provider = new MessageProvider(language.defaultLanguage());
        provider.loadBundledDefaults(ConfigurationWiring.class.getClassLoader());

        Path messagesDir = dataDir.resolve("messages");
        if (Files.isDirectory(messagesDir)) {
            try (java.util.stream.Stream<Path> files = Files.list(messagesDir)) {
                for (Path file : files.toList()) {
                    String name = file.getFileName().toString();
                    if (!name.startsWith("messages_") || !name.endsWith(".conf")) {
                        continue;
                    }
                    String locale = name.substring("messages_".length(), name.length() - ".conf".length());
                    try {
                        provider.loadFromFile(locale, file);
                    } catch (IOException e) {
                        LOGGER.warning("Failed loading the message catalog " + file + ": " + e.getMessage());
                    }
                }
            } catch (IOException e) {
                LOGGER.warning("Failed listing the messages folder " + messagesDir + ": " + e.getMessage());
            }
        }
        java.util.Set<java.util.Locale> found = new java.util.HashSet<>();
        found.add(language.defaultLocale());
        found.add(java.util.Locale.ENGLISH);
        found.add(java.util.Locale.forLanguageTag("tr"));
        if (Files.isDirectory(messagesDir)) {
            try (java.util.stream.Stream<Path> files = Files.list(messagesDir)) {
                files.map(file -> file.getFileName().toString())
                        .filter(name -> name.startsWith("messages_") && name.endsWith(".conf"))
                        .map(name -> name.substring("messages_".length(), name.length() - ".conf".length()))
                        .map(tag -> java.util.Locale.forLanguageTag(tag.replace('_', '-')))
                        .forEach(found::add);
            } catch (IOException e) {
                LOGGER.warning("Failed listing the messages folder " + messagesDir + ": " + e.getMessage());
            }
        }
        com.uxplima.uxmskyblock.bukkit.i18n.PlayerLanguage players =
                com.uxplima.uxmskyblock.bukkit.i18n.PlayerLanguage.of(dataDir, language.settings(), found);
        return new Messages(provider, players.resolver(), ThemeSource.load(dataDir), players);
    }

    static void validate(ConfigurationWiring wiring) {
        if (wiring.nodeConfig().nodeId() == null
                || wiring.nodeConfig().nodeId().value().isBlank()) {
            throw new IllegalStateException(
                    "Fail-closed configuration error: ServerNodeConfiguration nodeId must not be blank.");
        }
        if (wiring.nodeConfig().worldName() == null
                || wiring.nodeConfig().worldName().isBlank()) {
            throw new IllegalStateException(
                    "Fail-closed configuration error: ServerNodeConfiguration worldName must not be blank.");
        }

        if (wiring.playerStateConfig().ambientCheckpointInterval().isNegative()
                || wiring.playerStateConfig().ambientCheckpointInterval().isZero()) {
            throw new IllegalStateException(
                    "Fail-closed configuration error: PlayerStateDurabilityConfig ambientCheckpointInterval must be strictly positive: "
                            + wiring.playerStateConfig().ambientCheckpointInterval());
        }

        for (com.uxplima.uxmskyblock.core.domain.limit.LimitQuota quota :
                wiring.limitConfig().quotas().values()) {
            if (quota.baseLimit() < 0 || quota.perTierBonus() < 0) {
                throw new IllegalStateException(
                        "Fail-closed configuration error: Limit quota cannot have negative base or tier bonus: "
                                + quota);
            }
        }

        if (wiring.performanceConfig().normalBlocksPerTick() <= 0
                || wiring.performanceConfig().normalChunksPerSec() <= 0) {
            throw new IllegalStateException(
                    "Fail-closed configuration error: Performance block/chunk quotas must be strictly positive.");
        }
    }
}
