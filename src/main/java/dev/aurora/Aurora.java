package dev.aurora;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Aurora implements ClientModInitializer {
    public enum Mod {
        ATMOSPHERE("Atmosphere", "Visual", true), CRUMBS("Crumbs", "Visual", true), JUMP("Jump Circles", "Visual", true),
        HITS("Hit Effects", "Visual", true), HALO("Halo", "Visual", true), HUD("HUD", "Visual", true),
        ESP("Player ESP", "Cheats", false), STORAGE("Storage ESP", "Cheats", false), BRIGHT("Fullbright", "Cheats", true),
        SPRINT("Auto Sprint", "Cheats", true), FLY("Ghost Fly", "Cheats", false);
        public final String title, group;
        public boolean on;
        public float anim;
        Mod(String t, String g, boolean d) { title = t; group = g; on = d; }
    }

    // name, first colour, second colour
    static final Object[][] THEMES = {{"Aurora", 0x5EF2C6, 0x8B6CFF}, {"Sakura", 0xFF9AD5, 0xFF5E8A},
            {"Ocean", 0x4FD8FF, 0x3A6BFF}, {"Ember", 0xFFC04F, 0xFF4F4F}};
    static int theme;
    static final Random R = new Random();
    static final List<double[]> rings = new ArrayList<>();
    private static boolean wasShift, wasGround = true, hadBright;
    private static double lastX, lastZ;
    private static int age;

    /** Blend between the two theme colours, t cycles 0..1. */
    static int color(float t) {
        float k = (float) (0.5 + 0.5 * Math.sin(t * Math.PI * 2));
        int a = (int) THEMES[theme][1], b = (int) THEMES[theme][2], out = 0;
        for (int s = 0; s <= 16; s += 8) out |= (int) (((a >> s) & 255) * (1 - k) + ((b >> s) & 255) * k) << s;
        return out;
    }

    @Override
    public void onInitializeClient() {
        load();
        HudElementRegistry.addLast(Identifier.of("aurora", "hud"), (ctx, tick) -> Gui.hud(ctx));
        ClientTickEvents.END_CLIENT_TICK.register(Aurora::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> Ghost.discard());
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && Mod.HITS.on)
                for (int i = 0; i < 40; i++)
                    spawn(dust(R.nextFloat(), 1.1f), entity.getX() + R.nextGaussian() * .45,
                            entity.getY() + 1 + R.nextGaussian() * .55, entity.getZ() + R.nextGaussian() * .45);
            // while in a ghost world nothing real gets hit
            return Ghost.active && world.isClient() ? ActionResult.FAIL : ActionResult.PASS;
        });
        AttackBlockCallback.EVENT.register((player, world, hand, pos, side) -> {
            if (!Ghost.active || !world.isClient()) return ActionResult.PASS;
            Ghost.mine(pos);
            return ActionResult.FAIL;
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!Ghost.active || !world.isClient()) return ActionResult.PASS;
            Ghost.use(hit.getBlockPos());
            return ActionResult.FAIL;
        });
    }

    static DustParticleEffect dust(float t, float size) { return new DustParticleEffect(color(t), size); }

    static void spawn(ParticleEffect p, double x, double y, double z) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) mc.world.addParticleClient(p, false, false, x, y, z, 0, 0, 0);
    }

    private static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        var p = mc.player;
        age++;
        boolean shift = InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT);
        if (shift && !wasShift && mc.currentScreen == null) mc.setScreen(new Gui());
        wasShift = shift;
        Ghost.tick();

        double x = p.getX(), y = p.getY(), z = p.getZ();
        boolean moving = Math.abs(x - lastX) + Math.abs(z - lastZ) > .02;
        lastX = x;
        lastZ = z;

        if (Mod.CRUMBS.on && moving)
            for (int i = 0; i < 2; i++)
                spawn(dust(age / 40f, 1.2f), x + R.nextGaussian() * .08, y + .15 + i * .12, z + R.nextGaussian() * .08);

        if (Mod.JUMP.on && wasGround && !p.isOnGround() && p.getVelocity().y > 0) rings.add(new double[]{x, y + .05, z, 0});
        wasGround = p.isOnGround();
        rings.removeIf(r -> {
            double rad = .3 + r[3] * .22;
            for (int i = 0; i < 48; i++) {
                double a = i * Math.PI / 24;
                spawn(dust(i / 48f, .8f), r[0] + Math.cos(a) * rad, r[1], r[2] + Math.sin(a) * rad);
            }
            return ++r[3] > 8;
        });

        if (Mod.HALO.on)
            for (int i = 0; i < 3; i++) {
                double a = age * .2 + i * Math.PI * 2 / 3;
                spawn(dust(i / 3f + age / 60f, .7f), x + Math.cos(a) * .55, y + 2.25, z + Math.sin(a) * .55);
            }

        if (Mod.ATMOSPHERE.on) {
            mc.world.setTime(mc.world.getTime(), 13000, false); // purple dusk sky
            for (int i = 0; i < 4; i++)
                spawn(i == 0 ? ParticleTypes.END_ROD : i == 1 ? ParticleTypes.FIREFLY : dust(R.nextFloat(), .6f),
                        x + R.nextGaussian() * 8, y + R.nextDouble() * 6, z + R.nextGaussian() * 8);
        }

        if (Mod.SPRINT.on && mc.options.forwardKey.isPressed() && !p.isSneaking() && !p.horizontalCollision) p.setSprinting(true);

        if (Mod.BRIGHT.on) {
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 420, 0, false, false, false));
            hadBright = true;
        } else if (hadBright) {
            p.removeStatusEffect(StatusEffects.NIGHT_VISION);
            hadBright = false;
        }
    }

    private static Path config() { return MinecraftClient.getInstance().runDirectory.toPath().resolve("aurora.txt"); }

    static void save() {
        StringBuilder s = new StringBuilder().append(theme).append('\n');
        for (Mod m : Mod.values()) if (m != Mod.FLY) s.append(m.name()).append('=').append(m.on).append('\n');
        try { Files.writeString(config(), s); } catch (Exception ignored) { }
    }

    private static void load() {
        try {
            List<String> lines = Files.readAllLines(config());
            theme = Math.floorMod(Integer.parseInt(lines.get(0)), THEMES.length);
            for (String l : lines.subList(1, lines.size())) {
                String[] kv = l.split("=");
                Mod.valueOf(kv[0]).on = Boolean.parseBoolean(kv[1]);
            }
        } catch (Exception ignored) { }
    }
}
