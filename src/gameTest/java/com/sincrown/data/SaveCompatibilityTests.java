package com.sincrown.data;

import static com.sincrown.sin.SinType.*;
import java.io.IOException;
import java.nio.file.Files;
import java.util.UUID;
import java.util.zip.ZipFile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder
@PrefixGameTestTemplate(false)
public final class SaveCompatibilityTests {
    @GameTest(template = "bastion/mobs/empty")
    public static void legacyProgress(GameTestHelper t) throws Exception {
        var old = TagParser.parseTag("{main:envy,envy_cleared:1b,paths:{envy:{karma:300,points:1,earned:4,unlocked:{mirror_ward:2,custom:1}}}}");
        var data = SinData.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        var path = data.paths().get(ENVY);
        t.assertTrue(data.main().orElseThrow() == ENVY && path.points() == 3 && path.karma() == 300
                && path.unlocked().get("custom") == 1 && data.paths().get(LUST).equals(PathProgress.NEW), "old path lost");
        var saved = SinData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        t.assertTrue(SinData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().equals(data), "duplicate refund");
        UUID host = UUID.randomUUID(), guest = UUID.randomUUID();
        var tag = TagParser.parseTag("{cleared:[envy,unknown,greed],tier_override:5,envy_rewards:{bad:2},winners_greed:[[I;1]]}");
        tag.getCompound("envy_rewards").putInt(guest.toString(), 2);
        tag.getList("winners_greed", Tag.TAG_INT_ARRAY).add(NbtUtils.createUUID(guest));
        var access = t.getLevel().registryAccess();
        var world = SinWorldData.load(tag, access);
        world.restoreWinners(host, data);
        world.restoreWinners(guest, SinData.empty().grant(ENVY));
        world = SinWorldData.load(world.save(new CompoundTag(), access), access);
        world.restoreWinners(host, data);
        t.assertTrue(!world.isDirty() && world.tier() == 5 && world.cleared().size() == 2
                && world.won(ENVY, host) && !world.won(ENVY, guest) && world.won(GREED, guest)
                && world.claimEnvy(host) == 0 && world.claimEnvy(guest) == 2 && world.claimEnvy(guest) == 0, "mixed players or replayed rewards");
        t.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void firstSnapshot(GameTestHelper t) throws IOException {
        var root = Files.createTempDirectory("sincrown-test");
        try {
            SaveBackup.snapshot(root);
            for (String name : new String[]{"level.dat", "playerdata/a.dat", "playerdata/a.dat_old", "data/sincrown_world.dat", "stats/a.json", "advancements/a.json"}) {
                Files.createDirectories(root.resolve(name).getParent());
                Files.writeString(root.resolve(name), "old");
            }
            SaveBackup.snapshot(root);
            Files.writeString(root.resolve("level.dat"), "new");
            SaveBackup.snapshot(root);
            try (var zip = new ZipFile(root.resolve("sincrown-backups/progress-v1.zip").toFile())) {
                t.assertTrue(zip.size() == 6 && zip.getEntry("playerdata/a.dat") != null
                        && new String(zip.getInputStream(zip.getEntry("level.dat")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).equals("old"), "snapshot overwritten or incomplete");
            }
        } finally {
            try (var files = Files.walk(root)) {
                for (var file : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
        t.succeed();
    }
}
