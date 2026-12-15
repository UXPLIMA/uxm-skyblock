package com.uxplima.uxmskyblock.bukkit.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Logger;

import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

public final class OneBlockPhaseFiles {

    public static final List<String> SHIPPED =
            List.of("plains", "underground", "snow", "ocean", "jungle", "nether", "end");

    private static final Logger LOGGER = Logger.getLogger(OneBlockPhaseFiles.class.getName());

    private OneBlockPhaseFiles() {}

    public static int moveIntoFiles(Path file, Path folder) throws IOException {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(folder, "folder");
        HoconConfigurationLoader loader =
                HoconConfigurationLoader.builder().path(file).build();
        CommentedConfigurationNode root = loader.load();
        List<? extends CommentedConfigurationNode> listed = root.node("phases").childrenList();
        if (listed.stream()
                .noneMatch(phase -> phase.isMap()
                        && OneBlockConfiguration.NAME
                                .matcher(phase.node("name").getString(""))
                                .matches())) {
            return 0;
        }
        List<Object> left = new ArrayList<>();
        int moved = 0;
        for (CommentedConfigurationNode phase : listed) {
            if (!phase.isMap()) {
                left.add(phase.raw() == null ? "" : phase.raw());
                continue;
            }
            String name = phase.node("name").getString("");
            if (!OneBlockConfiguration.NAME.matcher(name).matches()) {
                LOGGER.warning(() -> "The OneBlock phase '" + name + "' in " + file.getFileName()
                        + " has no name a file can have, so it stays written in the list.");
                left.add(phase.raw());
                continue;
            }
            Path target = folder.resolve(name + ".conf");
            if (Files.exists(target)) {
                LOGGER.warning(() -> "The OneBlock phase '" + name + "' is written in " + file.getFileName()
                        + " and oneblock/phases/" + name + ".conf is there already. The file is kept, and the phase"
                        + " as the list wrote it is in " + file.getFileName() + ".bak.");
            } else {
                Files.createDirectories(folder);
                CommentedConfigurationNode written = CommentedConfigurationNode.root();
                written.set(phase.raw());
                written.removeChild("name");
                HoconConfigurationLoader.builder().path(target).build().save(written);
                moved++;
            }
            left.add(name);
        }
        Files.copy(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
        CommentedConfigurationNode phases = root.node("phases");
        phases.raw(null);
        for (Object each : left) {
            phases.appendListNode().set(each);
        }
        loader.save(root);
        int count = moved;
        LOGGER.info(() -> count + " OneBlock phases were moved out of " + file.getFileName()
                + " into oneblock/phases, a file each. The file as it was is beside it as " + file.getFileName()
                + ".bak.");
        return moved;
    }
}
