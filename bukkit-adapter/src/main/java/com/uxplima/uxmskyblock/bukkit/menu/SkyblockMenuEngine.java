package com.uxplima.uxmskyblock.bukkit.menu;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import com.uxplima.uxmlib.common.Log;
import com.uxplima.uxmlib.gui.GuiText;
import com.uxplima.uxmlib.gui.anvil.AnvilInput;
import com.uxplima.uxmlib.gui.input.TextInputInstaller;
import com.uxplima.uxmlib.gui.style.MenuSoundsFile;
import com.uxplima.uxmlib.menu.MenuBasics;
import com.uxplima.uxmlib.menu.Menus;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.binding.PlaceholderRegistry;
import com.uxplima.uxmlib.menu.render.ItemRenderer;
import com.uxplima.uxmlib.menu.render.MenuRenderer;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.runtime.MenuListener;
import com.uxplima.uxmlib.menu.spec.MenuSpec;
import com.uxplima.uxmlib.menu.spec.MenuSpecLoader;
import com.uxplima.uxmlib.scheduler.PaperScheduler;
import com.uxplima.uxmskyblock.bukkit.bedrock.LateBedrockDetector;
import com.uxplima.uxmskyblock.bukkit.bedrock.LateBedrockScreen;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;

public final class SkyblockMenuEngine implements AutoCloseable {

    private static final Logger LOGGER = Logger.getLogger(SkyblockMenuEngine.class.getName());

    private final MenuBindings bindings = new MenuBindings();
    private final Menus menus;
    private final MenuListener listener;

    private final MenuSoundsFile sounds;

    private final Path menusDir;
    private final AnvilInput anvilInput;
    private final TextInputInstaller.Installed textInput;
    private final List<String> loaded = new ArrayList<>();

    private final Map<UUID, Map<String, String>> lastValues = new ConcurrentHashMap<>();

    private final Map<UUID, Map<String, List<?>>> lastLists = new ConcurrentHashMap<>();

    public SkyblockMenuEngine(Plugin plugin, Messages messages, Path dataDir) {
        Objects.requireNonNull(plugin, "plugin must not be null");
        Objects.requireNonNull(messages, "messages must not be null");
        Objects.requireNonNull(dataDir, "dataDir must not be null");

        this.menusDir = dataDir.resolve("menus");
        GuiText words = new CatalogueMenuWords(messages);
        com.uxplima.uxmlib.text.style.Styler styler = messages.styler();
        ItemRenderer itemRenderer = new ItemRenderer(words, styler::theme, bindings.placeholders());
        MenuRenderer renderer = new MenuRenderer(itemRenderer, bindings.conditions(), bindings.contents());
        PaperScheduler scheduler = new PaperScheduler(plugin);

        this.menus = Menus.builder(renderer, scheduler, bindings.lists())
                .openRegistries(bindings.actions(), bindings.conditions())
                .bedrock(
                        LateBedrockDetector.forServer(Bukkit.getServer()),
                        LateBedrockScreen.forServer(Bukkit.getServer()))
                .pagedLists(bindings.pagedLists())
                .build();
        AnvilInput anvil = new AnvilInput(plugin);
        anvil.install();
        this.anvilInput = anvil;
        this.textInput = TextInputInstaller.install(
                plugin,
                dataDir,
                anvil,
                words,
                scheduler,
                Log.of(LOGGER),
                LateBedrockDetector.forServer(Bukkit.getServer()),
                LateBedrockScreen.forServer(Bukkit.getServer()));

        this.sounds = MenuSoundsFile.read(dataDir.resolve("config.conf"), "menu.sounds");
        this.listener = MenuListener.builder(renderer, bindings.actions(), bindings.conditions(), scheduler, plugin)
                .pagedLists(bindings.pagedLists())
                .textPrompt(this.textInput.textInput()::promptResolved)
                .contents(bindings.contents())
                .feedback(sounds)
                .build();

        MenuBasics.register(bindings);
        answerArguments(bindings.placeholders());
        answerEntries(bindings.placeholders());
        bindings.action("message", ctx -> {
            String line = ctx.arg().strip();
            if (line.startsWith("@")) {
                messages.sendPlain(ctx.player(), line.substring(1));
            } else {
                ctx.player().sendMessage(messages.provider().renderTemplate(line));
            }
        });
        bindings.condition("at-least", SkyblockMenuEngine::atLeast);

        bindings.action("open", ctx -> {
            String target = ctx.arg().strip();
            menus.open(ctx.player(), target, null, 0, valuesFor(ctx.player().getUniqueId()));
        });
    }

    static void answerArguments(PlaceholderRegistry placeholders) {
        placeholders.fallback(
                id -> id.startsWith(ARGUMENT),
                (id, ctx) -> ctx.arguments().getOrDefault(id.substring(ARGUMENT.length()), ""));
    }

    private static final String ARGUMENT = "argument_";

    static void answerEntries(PlaceholderRegistry placeholders) {
        placeholders.fallback(
                id -> id.startsWith(ENTRY),
                (id, ctx) -> MenuRow.of(ctx)
                        .map(row -> row.words().getOrDefault(id.substring(ENTRY.length()), ""))
                        .orElse(""));
    }

    private static final String ENTRY = "entry_";

    static boolean atLeast(MenuContext ctx, Map<String, String> args) {
        java.util.Scanner words = new java.util.Scanner(args.getOrDefault("value", ""));
        String name = words.hasNext() ? words.next() : "";
        String number = words.hasNext() ? words.next() : "";
        if (name.isEmpty() || number.isEmpty() || words.hasNext()) {
            return false;
        }
        try {
            long have = Long.parseLong(ctx.arguments().getOrDefault(name, "").strip());
            return have >= Long.parseLong(number);
        } catch (NumberFormatException notANumber) {
            return false;
        }
    }

    private Map<String, String> valuesFor(UUID viewer) {
        return lastValues.getOrDefault(viewer, Map.of());
    }

    public void forget(UUID viewer) {
        lastValues.remove(Objects.requireNonNull(viewer, "viewer must not be null"));
        lastLists.remove(viewer);
    }

    public void handedList(String id) {
        Objects.requireNonNull(id, "id must not be null");
        bindings.list(
                id,
                ctx -> lastLists
                        .getOrDefault(ctx.viewer().getUniqueId(), Map.of())
                        .getOrDefault(id, List.of()));
    }

    public void reloadSounds() {
        sounds.reload();
    }

    public void loadSpecs() {
        if (!Files.isDirectory(menusDir)) {
            return;
        }
        MenuSpecLoader loader = new MenuSpecLoader();
        try (Stream<Path> files = Files.list(menusDir)) {
            for (Path file : files.sorted().toList()) {
                String name = file.getFileName().toString();
                if (!name.endsWith(".conf")) {
                    continue;
                }
                String id = name.substring(0, name.length() - ".conf".length()).toLowerCase(Locale.ROOT);
                try {
                    MenuSpec spec = loader.load(file);
                    menus.registerSpec(id, spec);
                    loaded.add(id);
                } catch (RuntimeException e) {
                    LOGGER.log(
                            Level.WARNING,
                            e,
                            () -> "The menu file " + file + " could not be read, so the menu it "
                                    + "describes will not open. Every other menu still works.");
                }
            }
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, e, () -> "The menus folder " + menusDir + " could not be listed.");
        }
    }

    public void install() {
        listener.install();
    }

    public MenuBindings bindings() {
        return bindings;
    }

    public Menus menus() {
        return menus;
    }

    public List<String> loadedSpecs() {
        return List.copyOf(loaded);
    }

    public boolean has(String specId) {
        return menus.registeredSpec(specId).isPresent();
    }

    public boolean open(Player viewer, String specId, Map<String, String> values) {
        Objects.requireNonNull(viewer, "viewer must not be null");
        Objects.requireNonNull(specId, "specId must not be null");
        Objects.requireNonNull(values, "values must not be null");
        if (!has(specId)) {
            return false;
        }
        lastValues.put(viewer.getUniqueId(), Map.copyOf(values));
        menus.open(viewer, specId, null, 0, values);
        return true;
    }

    public boolean open(Player viewer, String specId, Map<String, String> values, Map<String, List<?>> lists) {
        Objects.requireNonNull(lists, "lists must not be null");
        if (!has(specId)) {
            return false;
        }
        lastLists.put(viewer.getUniqueId(), Map.copyOf(lists));
        return open(viewer, specId, values);
    }

    public boolean openHolding(Player viewer, String specId, Object subject, Map<String, String> values) {
        Objects.requireNonNull(viewer, "viewer must not be null");
        Objects.requireNonNull(specId, "specId must not be null");
        Objects.requireNonNull(subject, "subject must not be null");
        Objects.requireNonNull(values, "values must not be null");
        if (!has(specId)) {
            return false;
        }
        lastValues.put(viewer.getUniqueId(), Map.copyOf(values));
        menus.open(viewer, specId, subject, 0, values);
        return true;
    }

    public void redraw(Player viewer, String specId, Map<String, List<?>> lists) {
        Objects.requireNonNull(viewer, "viewer must not be null");
        Objects.requireNonNull(specId, "specId must not be null");
        Objects.requireNonNull(lists, "lists must not be null");
        lastLists.merge(viewer.getUniqueId(), Map.copyOf(lists), (held, fresh) -> {
            Map<String, List<?>> both = new java.util.HashMap<>(held);
            both.putAll(fresh);
            return Map.copyOf(both);
        });
        menus.redraw(viewer, specId);
    }

    public boolean showing(Player viewer, String specId) {
        org.bukkit.inventory.Inventory top = viewer.getOpenInventory().getTopInventory();
        return top != null && menus.menuIdOf(top).filter(specId::equals).isPresent();
    }

    public void action(String id, java.util.function.Consumer<MenuActionContext> handler) {
        bindings.action(id, handler);
    }

    public Optional<MenuSpec> spec(String specId) {
        return menus.registeredSpec(specId);
    }

    @Override
    public void close() {
        lastValues.clear();
        lastLists.clear();
        textInput.uninstall().run();
        anvilInput.uninstall();
        listener.uninstall();
        menus.shutdown();
    }
}
