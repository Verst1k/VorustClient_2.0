package vorust.gui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/** Flat fills only: no custom shaders, so GL translation layers on Android can run it. */
final class Draw {
    static final int BG = 0xF018100D;
    static final int SIDE = 0xF0130C0A;
    static final int CARD = 0xFF231712;
    static final int CHIP = 0xFF3A2216;
    static final int LINE = 0xFF3A2820;
    static final int ACCENT = 0xFFE8742A;
    static final int TEXT = 0xFFF2E6DE;
    static final int MUTED = 0xFF9C8578;
    static final int HUD = 0xD91E120D;

    private Draw() {}

    /** Rounded rectangle drawn as horizontal strips. */
    static void round(DrawContext c, int x, int y, int w, int h, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            c.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            c.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        c.fill(x, y + r, x + w, y + h - r, color);
    }

    static void text(DrawContext c, TextRenderer font, String text, int x, int y, int color) {
        c.drawText(font, text, x, y, color, false);
    }

    /** Item icon at a reduced size. */
    static void item(DrawContext c, ItemStack stack, int x, int y, float scale) {
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().scale(scale, scale);
        c.drawItem(stack, 0, 0);
        c.getMatrices().popMatrix();
    }
}
