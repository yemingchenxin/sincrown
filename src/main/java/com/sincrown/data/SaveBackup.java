package com.sincrown.data;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/** One snapshot of existing character files before this migration first loads them. */
public final class SaveBackup {
    private SaveBackup() {}

    public static void beforeStart(ServerAboutToStartEvent event) {
        try {
            snapshot(event.getServer().getWorldPath(LevelResource.ROOT));
        } catch (IOException e) {
            LogUtils.getLogger().error("Cannot back up SinCrown progress; make a manual world backup", e);
        }
    }

    static void snapshot(Path root) throws IOException {
        Path backup = root.resolve("sincrown-backups/progress-v1.zip");
        if (Files.exists(backup) || !Files.exists(root.resolve("level.dat"))
                && !Files.exists(root.resolve("data/sincrown_world.dat"))) return;
        Path dir = Files.createDirectories(backup.getParent());
        Path temp = Files.createTempFile(dir, "progress-", ".tmp");
        try {
            try (var zip = new ZipOutputStream(Files.newOutputStream(temp))) {
                for (var name : List.of("level.dat", "level.dat_old", "data/sincrown_world.dat")) {
                    copy(root, root.resolve(name), zip);
                }
                for (var name : List.of("playerdata", "advancements", "stats")) {
                    Path folder = root.resolve(name);
                    if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) continue;
                    try (var files = Files.newDirectoryStream(folder, name.equals("playerdata") ? "*.dat{,_old}" : "*.json")) {
                        for (var file : files) copy(root, file, zip);
                    }
                }
            }
            Files.move(temp, backup);
            LogUtils.getLogger().info("Saved SinCrown progress snapshot to {}", backup);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void copy(Path root, Path file, ZipOutputStream zip) throws IOException {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return;
        zip.putNextEntry(new ZipEntry(root.relativize(file).toString().replace('\\', '/')));
        Files.copy(file, zip);
        zip.closeEntry();
    }
}
