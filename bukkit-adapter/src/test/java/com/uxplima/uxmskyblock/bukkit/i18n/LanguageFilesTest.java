package com.uxplima.uxmskyblock.bukkit.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.uxplima.uxmskyblock.bukkit.config.LanguageConfiguration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

class LanguageFilesTest {

    private static final Set<String> SECOND_WORDS = Set.of(
            "ac",
            "ally",
            "bounds",
            "c",
            "challenges",
            "chest",
            "explore",
            "go",
            "recalc",
            "settings",
            "upgrade",
            "value");

    private final MessageProvider shipped = shipped();

    @ParameterizedTest
    @ValueSource(strings = {"tr", "de", "es", "fr", "pt", "ru"})
    void everyLanguageHasEveryEnglishLine(String language) {
        Set<String> missing = lines("en");
        missing.removeAll(lines(language));

        assertThat(lines("en")).isNotEmpty();
        assertThat(missing).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "tr", "de", "es", "fr", "pt", "ru"})
    void everyIslandCommandIsDescribed(String language) throws Exception {
        List<String> undescribed = islandCommands().stream()
                .filter(command -> !SECOND_WORDS.contains(command))
                .filter(command -> !lines(language).contains("help.commands." + command + ".description"))
                .toList();

        assertThat(undescribed).isEmpty();
    }

    private Set<String> lines(String language) {
        Set<String> lines = new TreeSet<>(shipped.getKeys(language));
        lines.addAll(shipped.getListKeys(language));
        return lines;
    }

    private static List<String> islandCommands() throws Exception {
        CommentedConfigurationNode file = HoconConfigurationLoader.builder()
                .url(LanguageFilesTest.class.getResource("/commands.conf"))
                .build()
                .load();
        return file.node("commands", "island", "subcommands").childrenMap().keySet().stream()
                .map(String::valueOf)
                .toList();
    }

    private static MessageProvider shipped() {
        MessageProvider provider = new MessageProvider(LanguageConfiguration.DEFAULT_LANGUAGE);
        provider.loadBundledDefaults(LanguageFilesTest.class.getClassLoader());
        return provider;
    }
}
