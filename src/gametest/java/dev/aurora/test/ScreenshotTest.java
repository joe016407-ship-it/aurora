package dev.aurora.test;

import dev.aurora.Ghost;
import dev.aurora.Gui;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;

import java.nio.file.Files;
import java.nio.file.Path;

/** Starts a world, takes screenshots of the client. */
public class ScreenshotTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();
            context.runOnClient(mc -> { mc.player.setYaw(0); mc.player.setPitch(-28); });
            context.waitTicks(80);
            context.takeScreenshot("1-sky");

            world.getServer().runCommand("execute at @p run summon minecraft:husk ~ ~ ~2.5 {NoAI:1b}");
            world.getServer().runCommand("execute at @p run setblock ~2 ~ ~4 minecraft:chest");
            context.runOnClient(mc -> {
                mc.player.setPitch(8);
                dev.aurora.Aurora.Mod.STORAGE.on = true;
            });
            context.waitTicks(20);
            context.getInput().pressKey(o -> o.attackKey);
            context.waitTicks(4);
            context.takeScreenshot("2-combat");

            context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_BACK));
            context.getInput().holdKey(o -> o.backKey);
            context.getInput().holdKey(o -> o.rightKey);
            context.waitTicks(20);
            context.getInput().holdKey(o -> o.jumpKey);
            context.waitTicks(5);
            context.takeScreenshot("3-movement");
            context.getInput().releaseKey(o -> o.backKey);
            context.getInput().releaseKey(o -> o.rightKey);
            context.getInput().releaseKey(o -> o.jumpKey);
            context.waitTicks(30);

            for (int page = 0; page < 3; page++) {
                int id = page;
                context.setScreen(() -> new Gui(id));
                context.waitTicks(15);
                context.takeScreenshot("4-menu-" + page);
            }
            context.setScreen(() -> null);

            context.runOnClient(mc -> {
                mc.options.setPerspective(Perspective.FIRST_PERSON);
                Ghost.enter(house(mc.runDirectory.toPath()));
                mc.player.setPitch(10);
            });
            context.waitTicks(60);
            context.takeScreenshot("5-schematic");
            context.runOnClient(mc -> Ghost.exit("test"));
        }
    }

    /** A small Sponge v2 schematic: a lit room. */
    private static Path house(Path run) {
        int w = 11, h = 5, l = 11;
        NbtCompound palette = new NbtCompound();
        String[] states = {"minecraft:air", "minecraft:dark_oak_planks", "minecraft:deepslate_bricks",
                "minecraft:sea_lantern", "minecraft:chest[facing=south]"};
        for (int i = 0; i < states.length; i++) palette.putInt(states[i], i);
        byte[] data = new byte[w * h * l];
        for (int y = 0; y < h; y++)
            for (int z = 0; z < l; z++)
                for (int x = 0; x < w; x++) {
                    boolean wall = x == 0 || z == 0 || x == w - 1 || z == l - 1;
                    int id = y == 0 ? 1 : wall || y == h - 1 ? 2 : 0;
                    if (y == h - 1 && x % 3 == 2 && z % 3 == 2) id = 3;
                    if (y == 1 && z == 1 && x > 2 && x < 8) id = 4;
                    data[x + z * w + y * w * l] = (byte) id;
                }
        NbtCompound root = new NbtCompound();
        root.putInt("Width", w);
        root.putInt("Height", h);
        root.putInt("Length", l);
        root.put("Palette", palette);
        root.putByteArray("BlockData", data);
        try {
            Path file = Files.createDirectories(run.resolve("schematics")).resolve("test.schem");
            NbtIo.writeCompressed(root, file);
            return file;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
