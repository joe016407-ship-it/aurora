package dev.aurora;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The click GUI (Right Shift). */
public class Gui extends Screen {
    private record Hit(int x, int y, int w, int h, Runnable run) { }
    private static final String[] TABS = {"Visual", "HUD", "Utility", "Schematics"};
    private final List<Hit> hits = new ArrayList<>();
    private final long opened = System.currentTimeMillis();
    private int mx, my, page, scroll;

    public Gui() { super(Text.literal("Aurora")); }

    public Gui(int page) { this(); this.page = page; }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext c, int x, int y, float d) { }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        mx = mouseX;
        my = mouseY;
        hits.clear();
        float a = Math.min(1, (System.currentTimeMillis() - opened) / 220f);
        float ease = 1 - (1 - a) * (1 - a) * (1 - a);
        c.fill(0, 0, width, height, Draw.argb((int) (ease * 150), 0x06050C));

        int w = 372, h = 212, x = (width - w) / 2, y = (height - h) / 2 + (int) ((1 - ease) * 24);
        Draw.glass(c, x, y, w, h, 12);
        c.fill(x + 98, y + 12, x + 99, y + h - 12, 0x22FFFFFF);
        Draw.glow(c, x + 18, y + 19, 3, Aurora.color(System.currentTimeMillis() % 3000 / 3000f), 255);
        Draw.text(c, "aurora", x + 28, y + 15, 0xFFFFFFFF);

        for (int i = 0; i < TABS.length; i++) {
            int id = i, ty = y + 40 + i * 24;
            boolean sel = page == i;
            if (sel || over(x + 10, ty, 80, 20)) Draw.round(c, x + 10, ty, 80, 20, 7, sel ? 0x30FFFFFF : 0x14FFFFFF);
            if (sel) Draw.round(c, x + 13, ty + 5, 2, 10, 1, Draw.argb(255, Aurora.color(0)));
            Draw.text(c, TABS[i], x + 21, ty + 6, sel ? 0xFFFFFFFF : 0xFF9C98B8);
            hits.add(new Hit(x + 10, ty, 80, 20, () -> { page = id; scroll = 0; }));
        }
        int ty = y + h - 28;
        Draw.round(c, x + 10, ty, 80, 18, 7, over(x + 10, ty, 80, 18) ? 0x30FFFFFF : 0x14FFFFFF);
        Draw.bar(c, x + 18, ty + 7, 16, 4);
        Draw.text(c, (String) Aurora.THEMES[Aurora.theme][0], x + 40, ty + 5, 0xFFE8E6F5);
        hits.add(new Hit(x + 10, ty, 80, 18, () -> { Aurora.theme = (Aurora.theme + 1) % Aurora.THEMES.length; Aurora.save(); }));

        int cx = x + 108, cy = y + 30;
        Draw.text(c, TABS[page], cx, y + 14, 0xFFFFFFFF);
        if (page < 3) {
            int i = 0;
            for (Aurora.Mod m : Aurora.Mod.values()) {
                if (!m.group.equals(TABS[page])) continue;
                card(c, m, cx + i % 2 * 130, cy + i / 2 * 29);
                i++;
            }
        } else schematics(c, cx, cy);
    }

    private void card(DrawContext c, Aurora.Mod m, int x, int y) {
        boolean on = m == Aurora.Mod.FLY ? Ghost.active && Ghost.fly : m.on;
        m.anim += ((on ? 1 : 0) - m.anim) * .22f;
        Draw.round(c, x, y, 124, 25, 7, over(x, y, 124, 25) ? 0x2CFFFFFF : 0x16FFFFFF);
        Draw.round(c, x, y, 124, 25, 7, Draw.argb((int) (m.anim * 45), Aurora.color(y / 300f)));
        Draw.text(c, m.title, x + 8, y + 9, on ? 0xFFFFFFFF : 0xFF9C98B8);
        Draw.round(c, x + 98, y + 8, 19, 10, 5, on ? Draw.argb(255, Aurora.color(y / 300f)) : 0xFF35324A);
        Draw.dot(c, x + 103 + m.anim * 9, y + 13, 3.6, 0xFFFFFFFF);
        hits.add(new Hit(x, y, 124, 25, () -> toggle(m)));
    }

    private void toggle(Aurora.Mod m) {
        if (m == Aurora.Mod.FLY) {
            if (Ghost.active) Ghost.exit("closed");
            else Ghost.enter(null);
            close();
        } else {
            m.on = !m.on;
            Hud.note(m.title, m.on);
            Aurora.save();
        }
    }

    private void schematics(DrawContext c, int x, int y) {
        if (Ghost.active) {
            row(c, "Leave ghost world", x, y, () -> { Ghost.exit("closed"); close(); });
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
            Draw.text(c, "Put .litematic or .schem files in", x, y + 4, 0xFF9C98B8);
            Draw.text(c, ".minecraft/schematics", x, y + 18, 0xFFFFFFFF);
        }
        scroll = Math.max(0, Math.min(scroll, files.size() - 7));
        for (Path f : files.subList(scroll, Math.min(files.size(), scroll + 7))) {
            row(c, textRenderer.trimToWidth(f.getFileName().toString(), 210), x, y, () -> { close(); Ghost.enter(f); });
            y += 24;
        }
    }

    private void row(DrawContext c, String label, int x, int y, Runnable run) {
        Draw.round(c, x, y, 254, 21, 7, over(x, y, 254, 21) ? 0x30FFFFFF : 0x16FFFFFF);
        Draw.text(c, label, x + 10, y + 7, 0xFFE8E6F5);
        hits.add(new Hit(x, y, 254, 21, run));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        scroll -= (int) Math.signum(v);
        return true;
    }

    private boolean over(int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (Hit hit : List.copyOf(hits))
            if (click.button() == 0 && over(hit.x, hit.y, hit.w, hit.h)) {
                hit.run.run();
                return true;
            }
        return false;
    }
}
