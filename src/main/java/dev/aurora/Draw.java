package dev.aurora;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Shared drawing helpers. */
public final class Draw {
    private static final Style FONT = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("aurora", "ui")));

    static int argb(int alpha, int rgb) { return Math.max(0, Math.min(255, alpha)) << 24 | (rgb & 0xFFFFFF); }

    static Text ui(String s) { return Text.literal(s).setStyle(FONT); }

    static int width(String s) { return MinecraftClient.getInstance().textRenderer.getWidth(ui(s)); }

    static void text(DrawContext c, String s, int x, int y, int color) {
        c.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, ui(s), x, y, color);
    }

    static void center(DrawContext c, String s, int x, int y, int color) { text(c, s, x - width(s) / 2, y, color); }

    static void round(DrawContext c, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        for (int i = 0; i < r; i++) {
            double edge = r - Math.sqrt(r * r - (r - i - .5) * (r - i - .5));
            int in = (int) Math.ceil(edge);
            int soft = argb((int) ((color >>> 24) * (in - edge)), color);
            for (int row : new int[]{y + i, y + h - i - 1}) {
                c.fill(x + in, row, x + w - in, row + 1, color);
                if (in > 0) {
                    c.fill(x + in - 1, row, x + in, row + 1, soft);
                    c.fill(x + w - in, row, x + w - in + 1, row + 1, soft);
                }
            }
        }
        c.fill(x, y + r, x + w, y + h - r, color);
    }

    /** Dark glass card with a soft glow and a lit top edge. */
    static void glass(DrawContext c, int x, int y, int w, int h, int r) {
        for (int i = 3; i > 0; i--) round(c, x - i, y - i, w + i * 2, h + i * 2, r + i, argb(14, Aurora.color(x / 500f)));
        round(c, x, y, w, h, r, 0xD80C0B14);
        c.fill(x + r, y, x + w - r, y + 1, argb(70, Aurora.color(y / 300f)));
    }

    static void bar(DrawContext c, int x, int y, int w, int h) {
        float t = System.currentTimeMillis() % 6000 / 6000f;
        for (int i = 0; i < w; i += 2)
            c.fill(x + i, y, x + Math.min(i + 2, w), y + h, argb(255, Aurora.color(t + i / 400f)));
    }

    /** A line in any direction, with sub-pixel precision. */
    static void line(DrawContext c, double x1, double y1, double x2, double y2, double thick, int color) {
        double dx = x2 - x1, dy = y2 - y1, len = Math.sqrt(dx * dx + dy * dy);
        if (len < .05 || len > 4000 || (color >>> 24) < 4) return;
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate((float) x1, (float) y1);
        m.rotate((float) Math.atan2(dy, dx));
        m.scale(.25f, .25f);
        int half = (int) Math.max(1, thick * 2);
        c.fill(0, -half, (int) Math.round(len * 4), half, color);
        m.popMatrix();
    }

    static void dot(DrawContext c, double x, double y, double radius, int color) {
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate((float) x, (float) y);
        m.scale((float) (radius / 16), (float) (radius / 16));
        round(c, -16, -16, 32, 32, 16, color);
        m.popMatrix();
    }

    static void glow(DrawContext c, double x, double y, double radius, int rgb, int alpha) {
        dot(c, x, y, radius * 3, argb(alpha / 9, rgb));
        dot(c, x, y, radius * 1.8, argb(alpha / 4, rgb));
        dot(c, x, y, radius, argb(alpha, rgb));
    }
}
