package dev.aurora;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;

import java.util.*;

/** Everything flat on screen. */
public final class Hud {
    private record Note(String text, boolean on, long at) { }
    private static final List<Note> notes = new ArrayList<>();
    static final Deque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private static final float[] press = new float[7];
    private static float targetHealth = 1;

    static void note(String text, boolean on) {
        notes.add(new Note(text, on, System.currentTimeMillis()));
        if (notes.size() > 4) notes.remove(0);
    }

    static void render(DrawContext c, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.options.hudHidden) return;
        Fx.render(c, delta);
        int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();
        long now = System.currentTimeMillis();

        if (Aurora.Mod.WATERMARK.on) {
            String info = "AURORA   " + mc.getCurrentFps() + " fps   "
                    + String.format("%.0f %.0f %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ());
            Draw.glass(c, 6, 6, Draw.width(info) + 22, 17, 8);
            Draw.glow(c, 14, 14.5, 2, Aurora.color(now % 3000 / 3000f), 255);
            Draw.text(c, info, 21, 10, 0xFFF1F0FA);
        }

        if (Aurora.Mod.LIST.on) {
            List<String> on = new ArrayList<>();
            for (Aurora.Mod m : Aurora.Mod.values())
                if (m.group.equals("Utility") && (m == Aurora.Mod.FLY ? Ghost.active && Ghost.fly : m.on)) on.add(m.title);
            on.sort(Comparator.comparingInt((String s) -> -Draw.width(s)));
            int y = 6;
            for (String s : on) {
                int tw = Draw.width(s);
                Draw.round(c, w - tw - 16, y, tw + 11, 12, 4, 0xC00C0B14);
                c.fill(w - 7, y + 3, w - 6, y + 9, Draw.argb(255, Aurora.color(y / 120f)));
                Draw.text(c, s, w - tw - 12, y + 2, 0xFFE8E6F5);
                y += 14;
            }
        }

        if (Aurora.Mod.COMPASS.on) {
            float yaw = mc.player.getYaw();
            String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
            for (int deg = 0; deg < 360; deg += 15) {
                float off = ((deg - yaw) % 360 + 540) % 360 - 180;
                if (Math.abs(off) > 65) continue;
                int x = (int) (w / 2f + off * 1.3f), alpha = (int) (255 * (1 - Math.abs(off) / 70));
                if (deg % 45 == 0) Draw.center(c, names[deg / 45], x, 6, Draw.argb(Math.max(20, alpha), deg % 90 == 0 ? 0xFFFFFF : 0x9C98B8));
                else c.fill(x, 9, x + 1, 13, Draw.argb(alpha / 2, 0xFFFFFF));
            }
            c.fill(w / 2, 16, w / 2 + 1, 20, Draw.argb(255, Aurora.color(0)));
        }

        if (Aurora.Mod.KEYS.on) {
            var o = mc.options;
            left.removeIf(t -> now - t > 1000);
            right.removeIf(t -> now - t > 1000);
            int y = h - 82;
            key(c, 0, "W", 28, y, 18, o.forwardKey.isPressed());
            key(c, 1, "A", 8, y + 20, 18, o.leftKey.isPressed());
            key(c, 2, "S", 28, y + 20, 18, o.backKey.isPressed());
            key(c, 3, "D", 48, y + 20, 18, o.rightKey.isPressed());
            key(c, 4, left.size() + " CPS", 8, y + 40, 28, o.attackKey.isPressed());
            key(c, 5, right.size() + " CPS", 38, y + 40, 28, o.useKey.isPressed());
            key(c, 6, "SPACE", 8, y + 60, 58, o.jumpKey.isPressed());
        }

        if (Aurora.Mod.ARMOR.on) {
            int x = w / 2 + 96, y = h - 20;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack s = mc.player.getEquippedStack(slot);
                if (s.isEmpty()) continue;
                c.drawItem(s, x, y);
                c.drawStackOverlay(mc.textRenderer, s, x, y);
                x += 18;
            }
        }

        if (Aurora.Mod.CARD.on && Fx.target != null) {
            var t = Fx.target;
            targetHealth += (Math.min(1, t.getHealth() / t.getMaxHealth()) - targetHealth) * .12f;
            int x = w / 2 + 16, y = h / 2 + 12;
            Draw.glass(c, x, y, 122, 36, 7);
            Draw.text(c, t.getName().getString(), x + 8, y + 6, 0xFFFFFFFF);
            Draw.text(c, String.format("%.1f HP   %d armor", t.getHealth(), t.getArmor()), x + 8, y + 17, 0xFF9C98B8);
            Draw.round(c, x + 8, y + 29, 106, 3, 1, 0xFF2B2940);
            Draw.bar(c, x + 8, y + 29, (int) (106 * targetHealth), 3);
        }

        if (Aurora.Mod.NOTIFY.on) {
            notes.removeIf(n -> now - n.at > 2200);
            int y = h - 46;
            for (Note n : notes) {
                long age = now - n.at;
                float in = Math.min(1, Math.min(age / 200f, (2200 - age) / 200f));
                int x = (int) (w - 126 * (1 - (1 - in) * (1 - in)));
                Draw.glass(c, x, y, 120, 20, 6);
                Draw.glow(c, x + 9, y + 10, 2, n.on ? 0x5EF2A0 : 0xFF6B81, 255);
                Draw.text(c, n.text + (n.on ? " on" : " off"), x + 17, y + 6, 0xFFE8E6F5);
                y -= 24;
            }
        }

        if (Ghost.active) {
            String s = "Ghost world  -  visual only  -  Right Shift to leave";
            int tw = Draw.width(s);
            Draw.glass(c, w / 2 - tw / 2 - 8, 26, tw + 16, 15, 7);
            Draw.center(c, s, w / 2, 29, Draw.argb(255, Aurora.color(.2f)));
        }
    }

    private static void key(DrawContext c, int id, String label, int x, int y, int wide, boolean down) {
        press[id] += ((down ? 1 : 0) - press[id]) * .25f;
        Draw.round(c, x, y, wide, 18, 4, 0xB40C0B14);
        Draw.round(c, x, y, wide, 18, 4, Draw.argb((int) (press[id] * 200), Aurora.color(x / 200f)));
        Draw.center(c, label, x + wide / 2, y + 5, 0xFFF1F0FA);
    }

    static void crosshair(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || !mc.options.getPerspective().isFirstPerson()) return;
        double x = c.getScaledWindowWidth() / 2.0, y = c.getScaledWindowHeight() / 2.0;
        int col = Draw.argb(240, mc.targetedEntity != null ? 0xFF6B81 : 0xFFFFFF);
        double gap = 2.5 + (1 - mc.player.getAttackCooldownProgress(0)) * 5;
        Draw.line(c, x - gap - 3.5, y, x - gap, y, .7, col);
        Draw.line(c, x + gap, y, x + gap + 3.5, y, .7, col);
        Draw.line(c, x, y - gap - 3.5, x, y - gap, .7, col);
        Draw.line(c, x, y + gap, x, y + gap + 3.5, .7, col);
        Draw.dot(c, x, y, .8, Draw.argb(255, Aurora.color(0)));
    }
}
