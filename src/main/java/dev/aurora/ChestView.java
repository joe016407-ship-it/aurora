package dev.aurora;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.Map;

public class ChestView extends Screen {
    private final Map<Integer, ItemStack> items;

    ChestView(Map<Integer, ItemStack> items) {
        super(Text.literal("Container"));
        this.items = items;
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext c, int x, int y, float d) { }

    @Override
    public void render(DrawContext c, int mx, int my, float d) {
        int x = width / 2 - 81, y = height / 2 - 27;
        c.fill(0, 0, width, height, 0x90000000);
        Gui.round(c, x - 8, y - 20, 178, 82, 8, 0xF00E0D16);
        Gui.rainbow(c, items.isEmpty() ? "Empty (or not saved in file)" : "Container", x, y - 13);
        for (int i = 0; i < 27; i++) {
            int sx = x + i % 9 * 18, sy = y + i / 9 * 18;
            c.fill(sx, sy, sx + 16, sy + 16, 0xFF221F33);
            ItemStack s = items.get(i);
            if (s == null) continue;
            c.drawItem(s, sx, sy);
            c.drawStackOverlay(textRenderer, s, sx, sy);
        }
    }
}
