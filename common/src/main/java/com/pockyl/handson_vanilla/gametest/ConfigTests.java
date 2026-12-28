package com.pockyl.handson_vanilla.gametest;

import net.minecraft.gametest.framework.GameTestHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.pockyl.handson_vanilla.client.VanillaConfig;
import com.pockyl.handson_vanilla.client.VanillaConfig.Switch;

/** The stations' switches: read from the file, changed in game and written back (GH #23). */
public final class ConfigTests {
    private ConfigTests() {
    }

    public static void stationSwitches(GameTestHelper helper) {
        try {
            Path folder = Files.createTempDirectory("handson_vanilla");
            Path file = folder.resolve("handson_vanilla.properties");
            Files.writeString(file, "lectern=false\nmounts=false\nfurnace=false\nanvil_blocks=mymod:anvil\n");
            try {
                VanillaConfig.load(folder);
                helper.assertTrue(!VanillaConfig.lectern() && !VanillaConfig.mounts() && !VanillaConfig.furnace(), "off in the file is off");
                helper.assertTrue(VanillaConfig.loom() && VanillaConfig.smoker(), "what the file does not name is on");
                Switch.LECTERN.set(true);
                Switch.ANVIL.set(false);
                Switch.SMOKER.set(false);
                helper.assertTrue(VanillaConfig.lectern() && !VanillaConfig.anvil(), "a change in game counts at once");
                helper.assertTrue(VanillaConfig.smoker(), "a furnace's look stays as the game started");
                VanillaConfig.save();
                VanillaConfig.load(folder);
                helper.assertTrue(VanillaConfig.lectern() && !VanillaConfig.anvil() && !VanillaConfig.smoker() && !VanillaConfig.mounts(),
                        "and is there after a restart");
                helper.assertTrue(Files.readString(file).contains("anvil_blocks=mymod:anvil"), "the lists stay in the file");
            } finally {
                Files.deleteIfExists(file);
                // Every switch and list as without a file, for the other tests.
                VanillaConfig.load(folder);
                Files.deleteIfExists(file);
                Files.deleteIfExists(folder);
            }
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
        helper.succeed();
    }
}
