package dev.aurora;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The click GUI (Right Shift) and the HUD. */
public class Gui extends Screen {
    private record Hit(int x, int y, int w, int h, Runnable run) { }
    private final List<Hit> hits = new ArrayList<>();
    private final long opened = System.currentTimeMillis();
    private int mx, my, page;

    public Gui() { super(Text.literal("Aurora")); }

    public Gui(int page) { this(); this.page = page; }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext c, int x, int y, float d) { }

    static void round(DrawContext c, int x, int y, int w, int h, int r, int argb) {
        for (int i = 0; i < r; i++) {
            int in = r - (int) Math.sqrt(r * r - (r - i - .5) * (r - i - .5));
            c.fill(x + in, y + i, x + w - in, y + i + 1, argb);
            c.fill(x + in, y + h - i - 1, x + w - in, y + h - i, argb);
        }
        c.fill(x, y + r, x + w, y + h - r, argb);
    }

    static void flow(DrawContext c, int x, int y, int w, int h) {
        float t = System.currentTimeMillis() % 4000 / 4000f;
        for (int i = 0; i < w; i += 2)
            c.fill(x + i, y, x + Math.min(i + 2, w), y + h, 0xFF000000 | Aurora.color(t + i / 300f));
    }

    static void rainbow(DrawContext c, String s, int x, int y) {
        var font = MinecraftClient.getInstance().textRenderer;
        float t = System.currentTimeMillis() % 3000 / 3000f;
        for (int i = 0; i < s.length(); i++) {
            String ch = String.valueOf(s.charAt(i));
            c.drawTextWithShadow(font, ch, x, y, 0xFF000000 | Aurora.color(t + i * .04f));
            x += font.getWidth(ch);
        }
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        mx = mouseX;
        my = mouseY;
        hits.clear();
        float a = Math.min(1, (System.currentTimeMillis() - opened) / 250f);
        float ease = 1 - (1 - a) * (1 - a) * (1 - a);
        c.fillGradient(0, 0, width, height, (int) (ease * 150) << 24 | 0x05040C,
                (int) (ease * 190) << 24 | (Aurora.color(.25f) >> 2 & 0x3F3F3F));

        int w = 320, h = 220, x = (width - w) / 2, y = (height - h) / 2 + (int) ((1 - ease) * 30);
        round(c, x - 2, y - 2, w + 4, h + 4, 10, 0x40000000 | Aurora.color(.1f));
        round(c, x, y, w, h, 9, 0xF00E0D16);
        rainbow(c, "A U R O R A", x + 14, y + 12);
        flow(c, x + 14, y + 25, w - 28, 2);

        String[] tabs = {"Visual", "Cheats", "Schematics"};
        for (int i = 0; i < tabs.length; i++) {
            int id = i;
            button(c, tabs[i], x + 12, y + 36 + i * 24, 76, 20, page == i, () -> page = id);
        }
        button(c, (String) Aurora.THEMES[Aurora.theme][0], x + 12, y + h - 30, 76, 20, false, () -> {
            Aurora.theme = (Aurora.theme + 1) % Aurora.THEMES.length;
            Aurora.save();
        });

        int cx = x + 100, cy = y + 36;
        if (page < 2) {
            for (Aurora.Mod m : Aurora.Mod.values()) {
                if (!m.group.equals(tabs[page])) continue;
                m.anim += ((m.on ? 1 : 0) - m.anim) * .2f;
                boolean over = over(cx, cy, 208, 24);
                round(c, cx, cy, 208, 24, 6, over ? 0xFF221F33 : 0xFF181624);
                c.drawTextWithShadow(textRenderer, m.title, cx + 10, cy + 8, m.on ? 0xFFFFFFFF : 0xFF8A86A0);
                round(c, cx + 172, cy + 7, 26, 11, 5, m.on ? 0xFF000000 | Aurora.color(cy / 300f) : 0xFF3A374C);
                round(c, cx + 174 + (int) (m.anim * 13), cy + 8, 9, 9, 4, 0xFFFFFFFF);
                hits.add(new Hit(cx, cy, 208, 24, () -> toggle(m)));
                cy += 28;
            }
        } else schematics(c, cx, cy);
    }

    private void toggle(Aurora.Mod m) {
        if (m == Aurora.Mod.FLY) {
            if (Ghost.active) Ghost.exit("closed");
            else Ghost.enter(null);
            close();
        } else {
            m.on = !m.on;
            Aurora.save();
        }
    }

    private void schematics(DrawContext c, int x, int y) {
        if (Ghost.active) {
            button(c, "Leave ghost world", x, y, 208, 22, true, () -> { Ghost.exit("closed"); close(); });
            return;
        }
        Path dir = MinecraftClient.getInstance().runDirectory.toPath().resolve("schematics");
        List<Path> files = new ArrayList<>();
        try {
            Files.createDirectories(dir);
            try (var s = Files.walk(dir, 3)) {
                s.filter(f -> f.toString().endsWith(".litematic") || f.toString().endsWith(".schem")).sorted().forEach(files::add);
            }
        } catch (Exception ignored) { }
        if (files.isEmpty()) {
            c.drawTextWithShadow(textRenderer, "Put .litematic / .schem files in", x, y + 4, 0xFFB0ACC8);
            c.drawTextWithShadow(textRenderer, ".minecraft/schematics", x, y + 18, 0xFFFFFFFF);
        }
        scroll = Math.max(0, Math.min(scroll, files.size() - 7));
        for (Path f : files.subList(scroll, Math.min(files.size(), scroll + 7))) {
            String n = f.getFileName().toString();
            button(c, textRenderer.trimToWidth(n, 195), x, y, 208, 22, false, () -> { close(); Ghost.enter(f); });
            y += 25;
        }
    }

    private int scroll;

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        scroll -= (int) Math.signum(v);
        return true;
    }

    private boolean over(int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    private void button(DrawContext c, String label, int x, int y, int w, int h, boolean selected, Runnable run) {
        round(c, x, y, w, h, 6, over(x, y, w, h) ? 0xFF2A2640 : selected ? 0xFF221F33 : 0xFF181624);
        if (selected) flow(c, x + 6, y + h - 2, w - 12, 1);
        c.drawCenteredTextWithShadow(textRenderer, label, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        hits.add(new Hit(x, y, w, h, run));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (Hit hit : List.copyOf(hits))
            if (click.button() == 0 && over(hit.x, hit.y, hit.w, hit.h)) {
                hit.run.run();
                return true;
            }
        return false;
    }

    static void hud(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        if (Aurora.Mod.STORAGE.on) storage(c, mc);
        if (Ghost.active) rainbow(c, "GHOST WORLD - visual only (Right Shift to leave)", 6, c.getScaledWindowHeight() - 14);
        if (!Aurora.Mod.HUD.on) return;

        round(c, 5, 5, 150, 20, 6, 0xC00E0D16);
        rainbow(c, "AURORA", 12, 11);
        c.drawTextWithShadow(mc.textRenderer, mc.getCurrentFps() + " fps", 62, 11, 0xFFFFFFFF);
        flow(c, 11, 23, 138, 1);
        String pos = String.format("%.0f %.0f %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ());
        c.drawTextWithShadow(mc.textRenderer, pos, 8, 30, 0xFFB0ACC8);

        int y = 5, w = c.getScaledWindowWidth();
        for (Aurora.Mod m : Aurora.Mod.values()) {
            boolean on = m == Aurora.Mod.FLY ? Ghost.active : m.on;
            if (!on || m == Aurora.Mod.HUD) continue;
            int tw = mc.textRenderer.getWidth(m.title);
            c.fill(w - tw - 12, y, w, y + 12, 0xA00E0D16);
            c.fill(w - 2, y, w, y + 12, 0xFF000000 | Aurora.color(y / 200f));
            rainbow(c, m.title, w - tw - 7, y + 2);
            y += 12;
        }
    }

    /** Boxes over containers in nearby chunks, seen through walls. */
    private static void storage(DrawContext c, MinecraftClient mc) {
        var eye = mc.player.getEyePos();
        double yaw = Math.toRadians(mc.player.getYaw()), pitch = Math.toRadians(mc.player.getPitch());
        double sy = Math.sin(yaw), cy = Math.cos(yaw), sp = Math.sin(pitch), cp = Math.cos(pitch);
        int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();
        double scale = h / 2.0 / Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2);
        int px = mc.player.getBlockX() >> 4, pz = mc.player.getBlockZ() >> 4;
        for (int i = -4; i <= 4; i++)
            for (int j = -4; j <= 4; j++)
                for (BlockEntity be : mc.world.getChunk(px + i, pz + j).getBlockEntities().values()) {
                    if (!(be instanceof ChestBlockEntity || be instanceof EnderChestBlockEntity
                            || be instanceof ShulkerBoxBlockEntity || be instanceof BarrelBlockEntity)) continue;
                    BlockPos b = be.getPos();
                    double dx = b.getX() + .5 - eye.x, dy = b.getY() + .5 - eye.y, dz = b.getZ() + .5 - eye.z;
                    double f = -sy * cp * dx - sp * dy + cy * cp * dz;
                    if (f < .5) continue;
                    double r = -cy * dx - sy * dz, u = -sy * sp * dx + cp * dy + cy * sp * dz;
                    int x = (int) (w / 2.0 + r / f * scale), y = (int) (h / 2.0 - u / f * scale);
                    int s = (int) Math.max(2, Math.min(40, scale * .45 / f)), col = 0xFF000000 | Aurora.color(.2f);
                    c.fill(x - s, y - s, x + s, y - s + 1, col);
                    c.fill(x - s, y + s - 1, x + s, y + s, col);
                    c.fill(x - s, y - s, x - s + 1, y + s, col);
                    c.fill(x + s - 1, y - s, x + s, y + s, col);
                }
    }
}
