package dev.aurora;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Aurora implements ClientModInitializer {
    public enum Mod {
        AURORA("Aurora Sky", "Visual", true),
        NIGHT("Night Time", "Visual", true),
        STARS("Shooting Stars", "Visual", true),
        FIREFLIES("Fireflies", "Visual", true),
        TRAIL("Ribbon Trail", "Visual", true),
        JUMP("Jump Waves", "Visual", true),
        HITS("Hit Sparks", "Visual", true),
        DAMAGE("Damage Numbers", "Visual", true),
        TARGET("Target Ring", "Visual", true),
        HALO("Halo", "Visual", true),
        OUTLINE("Block Glow", "Visual", true),
        WATERMARK("Info Bar", "HUD", true),
        COMPASS("Compass", "HUD", true),
        KEYS("Keystrokes", "HUD", true),
        CARD("Target Card", "HUD", true),
        ARMOR("Armor", "HUD", true),
        CROSSHAIR("Crosshair", "HUD", true),
        NOTIFY("Toasts", "HUD", true),
        LIST("Module List", "HUD", true),
        ESP("Player ESP", "Utility", false),
        STORAGE("Storage ESP", "Utility", false),
        TRACERS("Tracers", "Utility", false),
        BRIGHT("Fullbright", "Utility", true),
        SPRINT("Auto Sprint", "Utility", true),
        ZOOM("Zoom (hold C)", "Utility", true),
        NOSHAKE("No Hurt Shake", "Utility", true),
        FLY("Ghost Fly", "Utility", false);
        public final String title, group;
        public boolean on;
        public float anim;
        Mod(String t, String g, boolean d) { title = t; group = g; on = d; }
    }

    // name, first colour, second colour
    static final Object[][] THEMES = {{"Violet", 0xB08CFF, 0x6C5CFF}, {"Aurora", 0x5EF2C6, 0x8B6CFF}, {"Sakura", 0xFF9AD5, 0xFF5E8A},
            {"Ocean", 0x4FD8FF, 0x3A6BFF}, {"Ember", 0xFFC04F, 0xFF4F4F}};
    static int theme;
    static final Random R = new Random();
    private static boolean wasShift, wasAttack, wasUse, hadBright;
    private static float zoom = 1, lastZoom = 1;

    public static float zoom(float delta) { return lastZoom + (zoom - lastZoom) * delta; }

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
        HudElementRegistry.addLast(Identifier.of("aurora", "hud"), (ctx, tick) -> Hud.render(ctx, tick.getTickProgress(false)));
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (ctx, tick) -> {
            if (Mod.CROSSHAIR.on) Hud.crosshair(ctx);
            else vanilla.render(ctx, tick);
        });
        ClientTickEvents.END_CLIENT_TICK.register(Aurora::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> { Ghost.discard(); Fx.clear(); });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && !Ghost.active) Fx.hit(entity);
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

    private static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        var p = mc.player;
        boolean shift = InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT);
        if (shift && !wasShift && mc.currentScreen == null) mc.setScreen(new Gui());
        wasShift = shift;
        Ghost.tick();
        Fx.tick(mc);

        boolean attack = mc.options.attackKey.isPressed(), use = mc.options.useKey.isPressed();
        if (attack && !wasAttack) Hud.left.add(System.currentTimeMillis());
        if (use && !wasUse) Hud.right.add(System.currentTimeMillis());
        wasAttack = attack;
        wasUse = use;

        lastZoom = zoom;
        boolean zooming = Mod.ZOOM.on && mc.currentScreen == null && InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_C);
        zoom += ((zooming ? .25f : 1) - zoom) * .5f;

        if (Mod.NIGHT.on) mc.world.setTime(mc.world.getTime(), 18000, false);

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
