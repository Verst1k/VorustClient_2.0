package vorust.gui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import vorust.Config;
import vorust.Gate;
import vorust.Module;
import vorust.Modules;
import vorust.Setting;

/**
 * Single window: categories on the left, module cards in two columns.
 * Drag cards to scroll, drag HUD blocks outside the window to move them.
 */
public final class ClickGui extends Screen {
    private static final int W = 420, H = 250, SIDE = 104, HEAD = 30, PAD = 8;
    private static final int CARD_W = (W - SIDE - PAD * 3) / 2, CARD_HEAD = 22, ROW = 20;
    private static Module.Category category = Module.Category.COMBAT;

    private record Card(Module module, int x, int y, int h) {}

    private final Screen parent;
    private Setting slider;
    private int sliderX;
    private Module binding;
    private int scroll, maxScroll, scrollStart;
    private boolean pressed, scrolling;
    private double pressX, pressY;

    public ClickGui(Screen parent) {
        super(Text.literal("VorustClient"));
        this.parent = parent;
    }

    private float scale() {
        return Math.min(1f, Math.min((width - 8) / (float) W, (height - 8) / (float) H));
    }

    private int originX() { return Math.round((width - W * scale()) / 2f); }

    private int originY() { return Math.round((height - H * scale()) / 2f); }

    /** Cards of the open category in window coordinates, each placed into the shorter column. */
    private List<Card> layout() {
        List<Card> cards = new ArrayList<>();
        int[] bottom = {HEAD, HEAD};
        for (Module m : Modules.ALL) {
            if (m.category != category) continue;
            int column = bottom[0] <= bottom[1] ? 0 : 1;
            int h = head(m) + m.settings.size() * ROW;
            cards.add(new Card(m, SIDE + PAD + column * (CARD_W + PAD), bottom[column] - scroll, h));
            bottom[column] += h + PAD;
        }
        maxScroll = Math.max(0, Math.max(bottom[0], bottom[1]) - H);
        return cards;
    }

    private List<OrderedText> description(Module m) {
        return textRenderer.wrapLines(Draw.styled(m.description), CARD_W - 16);
    }

    /** Card header: title row plus the description lines. */
    private int head(Module m) {
        return CARD_HEAD + description(m).size() * 10 + 2;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // No blur: it is one of the most expensive passes on mobile GPUs.
        context.fill(0, 0, width, height, 0x80000000);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        float s = scale();
        double mx = (mouseX - originX()) / s, my = (mouseY - originY()) / s;
        if (slider != null) slide(mx);
        if (pressed && (scrolling || Math.abs(my - pressY) > 6)) {
            scrolling = true;
            scroll = (int) (scrollStart + pressY - my);
        }
        List<Card> cards = layout();
        scroll = Math.max(0, Math.min(maxScroll, scroll));

        c.getMatrices().pushMatrix();
        c.getMatrices().translate(originX(), originY());
        c.getMatrices().scale(s, s);
        Draw.round(c, 0, 0, W, H, 10, Draw.BG);
        Draw.round(c, 0, 0, SIDE, H, 10, Draw.SIDE);
        Draw.round(c, 10, 9, 12, 12, 4, Draw.ACCENT);
        Draw.text(c, textRenderer, "Vorust", 27, 11, Draw.TEXT);

        int y = HEAD + 6;
        for (Module.Category each : Module.Category.values()) {
            boolean open = each == category;
            if (open) Draw.round(c, 6, y, SIDE - 12, 20, 5, Draw.CHIP);
            Draw.round(c, 13, y + 7, 6, 6, 2, open ? Draw.ACCENT : Draw.LINE);
            Draw.text(c, textRenderer, each.title, 25, y + 6, open ? Draw.TEXT : Draw.MUTED);
            y += 24;
        }
        Draw.text(c, textRenderer, client.getSession().getUsername(), 10, H - 16, Draw.MUTED);
        Draw.text(c, textRenderer, category.title, SIDE + PAD, 11, Draw.TEXT);
        c.fill(SIDE, HEAD - 3, W, HEAD - 2, Draw.LINE);

        boolean single = Gate.singleplayer(client);
        c.enableScissor(SIDE, HEAD, W, H - 4);
        for (Card card : cards) drawCard(c, card, single);
        c.disableScissor();
        c.getMatrices().popMatrix();
    }

    private void drawCard(DrawContext c, Card card, boolean single) {
        Module m = card.module();
        int x = card.x(), y = card.y();
        Draw.round(c, x, y, CARD_W, card.h(), 6, Draw.CARD);
        boolean locked = m.singleplayerOnly && !single;
        Draw.text(c, textRenderer, m.name, x + 8, y + 7, locked ? Draw.MUTED : Draw.TEXT);

        String key = keyLabel(m);
        int keyWidth = keyWidth(m);
        Draw.round(c, x + CARD_W - 34 - keyWidth, y + 5, keyWidth, 12, 3, Draw.CHIP);
        c.enableScissor(x + CARD_W - 34 - keyWidth, y + 5, x + CARD_W - 34, y + 17);
        Draw.text(c, textRenderer, key, x + CARD_W - 30 - keyWidth, y + 7, Draw.MUTED);
        c.disableScissor();
        if (m.toggleable) toggle(c, x + CARD_W - 28, y + 5, m.enabled());

        int line = y + 19;
        for (OrderedText text : description(m)) {
            c.drawText(textRenderer, text, x + 8, line, Draw.MUTED, false);
            line += 10;
        }

        int row = y + head(m);
        for (Setting setting : m.settings) {
            c.fill(x + 8, row, x + CARD_W - 8, row + 1, Draw.LINE);
            String label = setting.title;
            if (setting.toggle) {
                Draw.text(c, textRenderer, label, x + 8, row + 6, Draw.MUTED);
                toggle(c, x + CARD_W - 28, row + 4, setting.on());
            } else if (setting.options != null) {
                String value = setting.options[(int) setting.get()];
                Draw.text(c, textRenderer, label, x + 8, row + 6, Draw.MUTED);
                Draw.text(c, textRenderer, value, x + CARD_W - 8 - Draw.width(textRenderer, value), row + 6, Draw.ACCENT);
            } else {
                String value = String.format("%.1f", setting.get());
                Draw.text(c, textRenderer, label, x + 8, row + 4, Draw.MUTED);
                Draw.text(c, textRenderer, value, x + CARD_W - 8 - Draw.width(textRenderer, value), row + 4, Draw.TEXT);
                int bar = CARD_W - 16;
                int filled = Math.round(bar * (setting.get() - setting.min) / (setting.max - setting.min));
                Draw.round(c, x + 8, row + 14, bar, 3, 1, Draw.CHIP);
                Draw.round(c, x + 8, row + 14, filled, 3, 1, Draw.ACCENT);
                Draw.round(c, x + 5 + filled, row + 12, 7, 7, 3, Draw.TEXT);
            }
            row += ROW;
        }
    }

    private String keyLabel(Module m) {
        return binding == m ? "..." : m.key > 0 ? Hud.keyName(m.key) : "key";
    }

    private int keyWidth(Module m) {
        return Math.min(48, Draw.width(textRenderer, keyLabel(m)) + 8);
    }

    private void toggle(DrawContext c, int x, int y, boolean on) {
        Draw.round(c, x, y, 20, 11, 5, on ? Draw.ACCENT : Draw.LINE);
        Draw.round(c, on ? x + 10 : x + 1, y + 1, 9, 9, 4, on ? Draw.TEXT : Draw.MUTED);
    }

    private void slide(double mx) {
        float part = (float) ((mx - sliderX) / (CARD_W - 16));
        slider.set(slider.min + part * (slider.max - slider.min));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double rawX = client.mouse.getScaledX(client.getWindow());
        double rawY = client.mouse.getScaledY(client.getWindow());
        float s = scale();
        double mx = (rawX - originX()) / s, my = (rawY - originY()) / s;

        if (mx < 0 || mx >= W || my < 0 || my >= H) {
            return Hud.press(rawX, rawY) || super.mouseClicked(click, doubled);
        }
        if (mx < SIDE) {
            int y = HEAD + 6;
            for (Module.Category each : Module.Category.values()) {
                if (my >= y && my < y + 20) {
                    category = each;
                    scroll = 0;
                    binding = null;
                }
                y += 24;
            }
            return true;
        }
        if (my < HEAD) return true;

        // Sliders react on press; everything else waits for release so a swipe can scroll.
        for (Card card : layout()) {
            if (mx < card.x() || mx >= card.x() + CARD_W) continue;
            int row = card.y() + head(card.module());
            for (Setting setting : card.module().settings) {
                if (!setting.toggle && setting.options == null && my >= row + 9 && my < row + ROW) {
                    slider = setting;
                    sliderX = card.x() + 8;
                    slide(mx);
                    return true;
                }
                row += ROW;
            }
        }
        pressed = true;
        scrolling = false;
        pressX = mx;
        pressY = my;
        scrollStart = scroll;
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (pressed && !scrolling) tap(pressX, pressY);
        pressed = false;
        scrolling = false;
        slider = null;
        Hud.release();
        return super.mouseReleased(click);
    }

    private void tap(double mx, double my) {
        for (Card card : layout()) {
            if (mx < card.x() || mx >= card.x() + CARD_W || my < card.y() || my >= card.y() + card.h()) continue;
            Module m = card.module();
            int head = head(m);
            if (my < card.y() + head) {
                double fromRight = card.x() + CARD_W - mx;
                if (fromRight > 32 && fromRight < 36 + keyWidth(m)) binding = binding == m ? null : m;
                else if (m.toggleable) m.setEnabled(!m.enabled());
                return;
            }
            int index = (int) (my - card.y() - head) / ROW;
            if (index < m.settings.size() && m.settings.get(index).toggle) {
                Setting setting = m.settings.get(index);
                setting.set(setting.on() ? 0 : 1);
            } else if (index < m.settings.size() && m.settings.get(index).options != null) {
                Setting setting = m.settings.get(index);
                setting.set((setting.get() + 1) % setting.options.length);
            }
            return;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (vertical * 16)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.getKeycode();
        if (binding != null) {
            boolean clear = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE
                    || key == GLFW.GLFW_KEY_BACKSPACE;
            if (key != GLFW.GLFW_KEY_RIGHT_SHIFT) binding.key = clear ? 0 : Math.max(0, key);
            binding = null;
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
