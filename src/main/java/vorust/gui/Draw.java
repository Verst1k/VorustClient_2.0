package vorust.gui;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import vorust.Modules;

/** Flat fills only: no custom shaders, so GL translation layers on Android can run it. */
final class Draw {
    static int BG, SIDE, CARD, CHIP, LINE, ACCENT, LIGHT, HUD;
    static final int TEXT = 0xFFF2EEEC;
    static final int MUTED = 0xFF948A88;

    /** BG, SIDE, CARD, CHIP, LINE, ACCENT, LIGHT, HUD; same order as the Theme setting. */
    private static final int[][] THEMES = {
            {0xF018100D, 0xF0130C0A, 0xFF231712, 0xFF3A2216, 0xFF3A2820, 0xFFE8742A, 0xFFFFC08A, 0xD91E120D},
            {0xF0120F1A, 0xF00E0B14, 0xFF1C1728, 0xFF2D2244, 0xFF2F2940, 0xFF9B6BFF, 0xFFCDB5FF, 0xD9161122},
            {0xF00D121A, 0xF00A0E14, 0xFF121B28, 0xFF172C44, 0xFF202F40, 0xFF3D9BFF, 0xFFA8D2FF, 0xD90E1622},
            {0xF00D1510, 0xF00A100C, 0xFF132018, 0xFF183624, 0xFF203428, 0xFF38C976, 0xFFA5EBC3, 0xD90E1A13},
            {0xF0121212, 0xF00D0D0D, 0xFF1C1C1C, 0xFF303030, 0xFF333333, 0xFFCFCFCF, 0xFFFFFFFF, 0xD9141414},
    };

    private static final Style SMOOTH =
            Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("vorust", "ui")));
    private static final Map<String, Text> CACHE = new HashMap<>();

    static {
        applyTheme();
    }

    static void applyTheme() {
        int[] t = THEMES[(int) Modules.INTERFACE.settings.get(0).get()];
        BG = t[0];
        SIDE = t[1];
        CARD = t[2];
        CHIP = t[3];
        LINE = t[4];
        ACCENT = t[5];
        LIGHT = t[6];
        HUD = t[7];
    }

    static Text styled(String text) {
        if (!Modules.INTERFACE.settings.get(1).on()) return Text.literal(text);
        if (CACHE.size() > 512) CACHE.clear();
        return CACHE.computeIfAbsent(text, t -> Text.literal(t).setStyle(SMOOTH));
    }

    static int width(TextRenderer font, String text) {
        return font.getWidth(styled(text));
    }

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
        c.drawText(font, styled(text), x, y, color, false);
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
