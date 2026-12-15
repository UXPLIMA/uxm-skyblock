package com.uxplima.uxmskyblock.bukkit.command;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.logging.Logger;

import org.bukkit.command.CommandSender;

import io.papermc.paper.command.brigadier.CommandSourceStack;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.uxplima.uxmlib.command.Gate;
import com.uxplima.uxmlib.command.annotation.ConfiguredCommands;
import org.jspecify.annotations.Nullable;

final class ConfiguredCommandTree {

    static final String ROOT = "island";

    private static final Logger LOGGER = Logger.getLogger(ConfiguredCommandTree.class.getName());

    private final @Nullable ConfiguredCommands names;

    record Branch(String key, String name, java.util.function.Predicate<CommandSourceStack> requirement) {}

    private final List<Branch> branches = new ArrayList<>();

    private final BiPredicate<CommandSender, String> reads;

    private final String rootKey;

    private final String rootWord;
    private final List<String> rootAliasesShipped;

    ConfiguredCommandTree(@Nullable ConfiguredCommands names) {
        this(names, (source, tag) -> true);
    }

    ConfiguredCommandTree(@Nullable ConfiguredCommands names, BiPredicate<CommandSender, String> reads) {
        this(names, reads, ROOT, ROOT, List.of("is"));
    }

    ConfiguredCommandTree(
            @Nullable ConfiguredCommands names,
            BiPredicate<CommandSender, String> reads,
            String rootKey,
            String rootWord,
            List<String> rootAliases) {
        this.names = names;
        this.reads = Objects.requireNonNull(reads, "reads");
        this.rootKey = Objects.requireNonNull(rootKey, "rootKey");
        this.rootWord = Objects.requireNonNull(rootWord, "rootWord");
        this.rootAliasesShipped = List.copyOf(rootAliases);
    }

    static boolean readerOf(String tag, Locale locale) {
        Locale wanted = Locale.forLanguageTag(tag);
        return wanted.getLanguage().equalsIgnoreCase(locale.getLanguage())
                && (wanted.getCountry().isEmpty() || wanted.getCountry().equalsIgnoreCase(locale.getCountry()));
    }

    List<String> rootAliases() {
        ConfiguredCommands.Entry root = root();
        List<String> aliases = new ArrayList<>(root.aliases());
        rootLocalized().keySet().stream()
                .filter(word -> !word.equals(root.name()) && !aliases.contains(word))
                .forEach(aliases::add);
        return List.copyOf(aliases);
    }

    Map<String, List<String>> rootLocalized() {
        return byWord(root());
    }

    private static Map<String, List<String>> byWord(ConfiguredCommands.Entry entry) {
        Map<String, List<String>> tagsByWord = new LinkedHashMap<>();
        entry.localizedAliases()
                .forEach((tag, words) -> words.forEach(word -> tagsByWord
                        .computeIfAbsent(word, ignored -> new ArrayList<>())
                        .add(tag)));
        return tagsByWord;
    }

    ConfiguredCommands.Entry root() {
        return entry(rootKey, rootWord, rootAliasesShipped);
    }

    ConfiguredCommands.Entry branch(String key) {
        return entry(ConfiguredCommands.branchKey(rootKey, key), key, List.of());
    }

    LiteralArgumentBuilder<CommandSourceStack> apply(LiteralArgumentBuilder<CommandSourceStack> built) {
        Objects.requireNonNull(built, "built");
        return rename(built, root().name());
    }

    LiteralArgumentBuilder<CommandSourceStack> applyToBranches(LiteralArgumentBuilder<CommandSourceStack> built) {
        Objects.requireNonNull(built, "built");
        return rename(built, built.getLiteral());
    }

    private LiteralArgumentBuilder<CommandSourceStack> rename(
            LiteralArgumentBuilder<CommandSourceStack> built, String rootName) {
        LiteralArgumentBuilder<CommandSourceStack> root = LiteralArgumentBuilder.<CommandSourceStack>literal(rootName)
                .requires(built.getRequirement())
                .executes(built.getCommand());
        Set<String> taken = new HashSet<>();
        List<CommandNode<CommandSourceStack>> kept = new ArrayList<>();
        for (CommandNode<CommandSourceStack> child : built.getArguments()) {
            if (child instanceof LiteralCommandNode<CommandSourceStack> literal) {
                taken.add(literal.getLiteral());
            }
            kept.add(child);
        }
        Set<String> answered = new HashSet<>();
        branches.clear();
        for (CommandNode<CommandSourceStack> child : kept) {
            if (!(child instanceof LiteralCommandNode<CommandSourceStack> literal)) {
                root.then(child);
                continue;
            }
            String key = literal.getLiteral();
            ConfiguredCommands.Entry entry = branch(key);
            if (!entry.enabled()) {
                continue;
            }
            List<String> words = new ArrayList<>();
            words.add(entry.name());
            words.addAll(entry.aliases());
            Map<String, List<String>> localized = byWord(entry);
            localized.keySet().stream().filter(word -> !words.contains(word)).forEach(words::add);
            for (String word : words) {
                boolean someoneElses = !word.equals(key) && taken.contains(word);
                if (someoneElses || !answered.add(word)) {
                    LOGGER.warning(() -> "commands.conf names the " + key + " branch '" + word
                            + "', which another branch already answers to, so it keeps its own word.");
                    if (answered.add(key)) {
                        root.then(copy(literal, key));
                        branches.add(new Branch(key, key, literal.getRequirement()));
                    }
                    continue;
                }
                List<String> tags = localized.get(word);
                if (tags != null
                        && !word.equals(entry.name())
                        && !entry.aliases().contains(word)) {
                    root.then(copy(literal, word)
                            .requires(Gate.of(literal.getRequirement())
                                    .and(Gate.shownTo(
                                            sender -> tags.stream().anyMatch(tag -> reads.test(sender, tag))))));
                    continue;
                }
                root.then(copy(literal, word));
                if (word.equals(entry.name())) {
                    branches.add(new Branch(key, word, literal.getRequirement()));
                }
            }
        }
        return root;
    }

    List<Branch> branches() {
        return List.copyOf(branches);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> copy(
            LiteralCommandNode<CommandSourceStack> node, String word) {
        LiteralArgumentBuilder<CommandSourceStack> copy = LiteralArgumentBuilder.<CommandSourceStack>literal(word)
                .requires(node.getRequirement())
                .executes(node.getCommand());
        if (node.getRedirect() != null) {
            return copy.forward(node.getRedirect(), node.getRedirectModifier(), node.isFork());
        }
        for (CommandNode<CommandSourceStack> child : node.getChildren()) {
            copy.then(child);
        }
        return copy;
    }

    private ConfiguredCommands.Entry entry(String key, String word, List<String> aliases) {
        ConfiguredCommands file = this.names;
        if (file == null) {
            return new ConfiguredCommands.Entry(word, aliases, true);
        }
        return file.entryOf(key, word);
    }
}
