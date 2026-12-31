package vorust.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import vorust.Module;
import vorust.Modules;
import vorust.math.Projection;
import vorust.mixin.GameRendererInvoker;

public final class Hud {
    private Hud() {}

    public static final class Element {
        public final String id;
        public int x, y;
        public float scale = 1f;
        int w, h;
        private boolean shown;

        private Element(String id, int x, int y, int w, int h) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        public void setScale(float value) {
            if (!Float.isNaN(value)) scale = Math.max(0.5f, Math.min(2.5f, value));
        }

        private boolean contains(double mx, double my) {
            return shown && mx >= x && mx < x + w * scale && my >= y && my < y + h * scale;
        }

        private boolean onHandle(double mx, double my) {
            return shown && Math.abs(mx - (x + w * scale)) <= 6 && Math.abs(my - (y + h * scale)) <= 6;
        }

        /** Keeps the block on screen, then draws it with its own origin and size. Pair with end(). */
        private void begin(DrawContext c) {
            x = Math.max(0, Math.min(x, c.getScaledWindowWidth() - Math.round(w * scale)));
            y = Math.max(0, Math.min(y, c.getScaledWindowHeight() - Math.round(h * scale)));
            shown = true;
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(x, y);
            c.getMatrices().scale(scale, scale);
        }

        private void end(DrawContext c) {
            if (editing()) {
                c.fill(0, 0, w, 1, Draw.ACCENT);
                c.fill(0, h - 1, w, h, Draw.ACCENT);
                c.fill(0, 0, 1, h, Draw.ACCENT);
                c.fill(w - 1, 0, w, h, Draw.ACCENT);
                Draw.round(c, w - 4, h - 4, 8, 8, 4, Draw.LIGHT);
            }
            c.getMatrices().popMatrix();
        }
    }

    private static Element dragged;
    private static boolean resizing;
    private static double grabX, grabY;

    private static boolean editing() {
        Screen screen = MinecraftClient.getInstance().currentScreen;
        return screen instanceof ClickGui || screen instanceof ChatScreen;
    }

    /** Starts moving a block, or resizing it when its corner is grabbed. */
    public static boolean press(double mx, double my) {
        for (Element e : ELEMENTS) {
            resizing = e.onHandle(mx, my);
            if (resizing || e.contains(mx, my)) {
                dragged = e;
                grabX = mx - e.x;
                grabY = my - e.y;
                return true;
            }
        }
        return false;
    }

    public static boolean release() {
        boolean was = dragged != null;
        dragged = null;
        return was;
    }

    private static void drag(MinecraftClient mc) {
        if (dragged == null) return;
        if (!editing()) {
            dragged = null;
            return;
        }
        double mx = mc.mouse.getScaledX(mc.getWindow()), my = mc.mouse.getScaledY(mc.getWindow());
        if (resizing) {
            dragged.setScale((float) Math.max((mx - dragged.x) / dragged.w, (my - dragged.y) / dragged.h));
        } else {
            dragged.x = (int) (mx - grabX);
            dragged.y = (int) (my - grabY);
        }
    }

    static final Element WATERMARK = new Element("watermark", 4, 4, 150, 15);
    static final Element INFO = new Element("info", 4, 22, 110, 15);
    static final Element KEYS = new Element("keybinds", 4, 46, 96, 30);
    static final Element POTION = new Element("potions", 4, 96, 120, 30);
    static final Element ARMOR = new Element("armor", 4, 170, 36, 52);
    static final Element COOLDOWN = new Element("cooldowns", 170, 4, 120, 30);
    static final Element TARGET = new Element("target", 170, 150, 140, 34);
    static final Element INVENTORY = new Element("inventory", 130, 60, 150, 52);
    static final Element STROKES = new Element("keystrokes", 4, 230, 56, 50);
    public static final List<Element> ELEMENTS =
            List.of(WATERMARK, INFO, KEYS, POTION, ARMOR, COOLDOWN, TARGET, INVENTORY, STROKES);

    /** One line of a list block: optional icons, label and a value chip. */
    private record Row(String name, String value, ItemStack item, Identifier sprite) {}

    private static final EquipmentSlot[] ARMOR_SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final EquipmentSlot[] TARGET_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
    private static final List<Module> listed = new ArrayList<>();
    private static final float[] point = new float[2];
    private static String fps = "", coords = "", ping = "", speed = "";
    private static long nextText;

    public static void render(DrawContext c, float tickProgress) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.options.hudHidden) return;
        TextRenderer font = mc.textRenderer;
        refreshText(mc);

        if (Modules.TARGET_ESP.active(mc)) targetEsp(c, mc, tickProgress);

        Draw.applyTheme();
        drag(mc);
        // Only blocks drawn this frame can be grabbed.
        for (Element e : ELEMENTS) e.shown = false;
        boolean editing = editing();
        if (Modules.WATERMARK.enabled()) watermark(c, font);
        if (Modules.INFO.enabled()) info(c, font);
        if (Modules.KEYBINDS.enabled()) list(c, font, KEYS, "Keybinds", keyRows(), editing);
        if (Modules.POTIONS.enabled()) list(c, font, POTION, "Potions", potionRows(mc), editing);
        if (Modules.COOLDOWNS.enabled()) list(c, font, COOLDOWN, "Cooldowns", cooldownRows(mc, tickProgress), editing);
        if (Modules.ARMOR_HUD.enabled()) armor(c, mc, editing);
        if (Modules.INVENTORY.enabled()) inventory(c, mc);
        if (Modules.TARGET_HUD.active(mc)) targetHud(c, mc);
        if (Modules.KEYSTROKES.enabled()) keystrokes(c, mc);
        if (Modules.ARRAY_LIST.enabled()) arrayList(c, mc);
    }

    private static void info(DrawContext c, TextRenderer font) {
        String line = coords + "  " + speed;
        INFO.w = Draw.width(font, line) + 18;
        INFO.begin(c);
        Draw.round(c, 0, 0, INFO.w, INFO.h, 6, Draw.HUD);
        Draw.round(c, 4, 5, 5, 5, 2, Draw.ACCENT);
        Draw.text(c, font, line, 13, 4, Draw.TEXT);
        INFO.end(c);
    }

    private static void keystrokes(DrawContext c, MinecraftClient mc) {
        STROKES.begin(c);
        key(c, mc, "W", mc.options.forwardKey, 19, 0, 18);
        key(c, mc, "A", mc.options.leftKey, 0, 17, 18);
        key(c, mc, "S", mc.options.backKey, 19, 17, 18);
        key(c, mc, "D", mc.options.rightKey, 38, 17, 18);
        key(c, mc, "Space", mc.options.jumpKey, 0, 34, 56);
        STROKES.end(c);
    }

    private static void key(DrawContext c, MinecraftClient mc, String label, KeyBinding bind, int x, int y, int w) {
        boolean down = bind.isPressed();
        Draw.round(c, x, y, w, 16, 4, down ? Draw.ACCENT : Draw.HUD);
        Draw.text(c, mc.textRenderer, label, x + (w - Draw.width(mc.textRenderer, label)) / 2, y + 4,
                down ? Draw.BG | 0xFF000000 : Draw.TEXT);
    }

    private static void watermark(DrawContext c, TextRenderer font) {
        Element e = WATERMARK;
        String[] parts = {"VorustClient", fps, ping};
        int width = 6;
        for (String part : parts) width += Draw.width(font, part) + 17;
        e.w = width;
        e.begin(c);
        Draw.round(c, 0, 0, e.w, e.h, 6, Draw.HUD);
        int x = 5;
        for (String part : parts) {
            Draw.round(c, x, 3, 9, 9, 3, Draw.CHIP);
            Draw.round(c, x + 3, 6, 3, 3, 1, Draw.ACCENT);
            Draw.text(c, font, part, x + 12, 4, Draw.TEXT);
            x += Draw.width(font, part) + 17;
        }
        e.end(c);
    }

    /** Title pill with a body under it. */
    private static void list(DrawContext c, TextRenderer font, Element e, String title, List<Row> rows, boolean editing) {
        if (rows.isEmpty() && !editing) return;
        int width = Draw.width(font, title) + 40;
        for (Row row : rows) {
            int icons = (row.item() == null ? 0 : 12) + (row.sprite() == null ? 0 : 12);
            width = Math.max(width, icons + Draw.width(font, row.name()) + Draw.width(font, row.value()) + 30);
        }
        e.w = width;
        e.h = 16 + (rows.isEmpty() ? 0 : rows.size() * 13 + 5);
        e.begin(c);
        int titleWidth = Draw.width(font, title) + 16;
        int titleX = (e.w - titleWidth) / 2;
        Draw.round(c, titleX, 0, titleWidth, 14, 5, Draw.HUD);
        Draw.text(c, font, title, titleX + 8, 3, Draw.TEXT);
        if (rows.isEmpty()) {
            e.end(c);
            return;
        }
        Draw.round(c, 0, 16, e.w, e.h - 16, 6, Draw.HUD);
        int y = 19;
        for (Row row : rows) {
            int x = 6;
            if (row.item() != null) {
                Draw.item(c, row.item(), x, y + 1, 0.6f);
                x += 12;
            }
            if (row.sprite() != null) {
                c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, row.sprite(), x, y + 1, 9, 9);
                x += 12;
            }
            Draw.text(c, font, row.name(), x, y + 2, Draw.TEXT);
            int valueWidth = Draw.width(font, row.value()) + 8;
            Draw.round(c, e.w - valueWidth - 4, y, valueWidth, 11, 3, Draw.CHIP);
            Draw.text(c, font, row.value(), e.w - valueWidth, y + 2, Draw.ACCENT);
            y += 13;
        }
        e.end(c);
    }

    private static List<Row> keyRows() {
        List<Row> rows = new ArrayList<>();
        for (Module m : Modules.ALL) {
            if (m.enabled() && m.key > 0) rows.add(new Row(m.name, keyName(m.key), null, null));
        }
        return rows;
    }

    static String keyName(int key) {
        return InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
    }

    private static List<Row> potionRows(MinecraftClient mc) {
        List<Row> rows = new ArrayList<>();
        for (StatusEffectInstance effect : mc.player.getStatusEffects()) {
            // The Fullbright effect is ours and would only clutter the list.
            if (!effect.shouldShowIcon()) continue;
            String name = effect.getEffectType().value().getName().getString();
            if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
            int seconds = effect.getDuration() / 20;
            String time = effect.isInfinite() ? "--:--" : String.format("%d:%02d", seconds / 60, seconds % 60);
            rows.add(new Row(name, time, null, InGameHud.getEffectTexture(effect.getEffectType())));
        }
        return rows;
    }

    private static List<Row> cooldownRows(MinecraftClient mc, float tickProgress) {
        List<Row> rows = new ArrayList<>();
        for (int slot = 0; slot < 36 && rows.size() < 6; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isEmpty() || !mc.player.getItemCooldownManager().isCoolingDown(stack)) continue;
            String name = stack.getName().getString();
            boolean listedAlready = false;
            for (Row row : rows) listedAlready |= row.name().equals(name);
            if (listedAlready) continue;
            float left = mc.player.getItemCooldownManager().getCooldownProgress(stack, tickProgress);
            rows.add(new Row(name, Math.round(left * 100) + "%", stack, null));
        }
        return rows;
    }

    private static void armor(DrawContext c, MinecraftClient mc, boolean editing) {
        List<ItemStack> worn = new ArrayList<>();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = mc.player.getEquippedStack(slot);
            if (!stack.isEmpty()) worn.add(stack);
        }
        if (worn.isEmpty() && !editing) return;
        ARMOR.h = Math.max(13, worn.size() * 13);
        ARMOR.begin(c);
        int y = 0;
        for (ItemStack stack : worn) {
            Draw.item(c, stack, 0, y, 0.7f);
            if (stack.isDamageable()) {
                Draw.text(c, mc.textRenderer, String.valueOf(stack.getMaxDamage() - stack.getDamage()),
                        14, y + 2, Draw.TEXT);
            }
            y += 13;
        }
        if (worn.isEmpty()) Draw.text(c, mc.textRenderer, "Armor", 0, 2, Draw.MUTED);
        ARMOR.end(c);
    }

    private static void inventory(DrawContext c, MinecraftClient mc) {
        Element e = INVENTORY;
        e.begin(c);
        Draw.round(c, 0, 0, e.w, e.h, 6, Draw.HUD);
        for (int slot = 9; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isEmpty()) continue;
            int x = 3 + (slot - 9) % 9 * 16;
            int y = 2 + (slot - 9) / 9 * 16;
            c.drawItem(stack, x, y);
            c.drawStackOverlay(mc.textRenderer, stack, x, y);
        }
        e.end(c);
    }

    /** Strings are rebuilt four times a second to avoid per-frame garbage on phones. */
    private static void refreshText(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        if (now < nextText) return;
        nextText = now + 250;
        PlayerListEntry entry = mc.getNetworkHandler() == null ? null
                : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        fps = mc.getCurrentFps() + " Fps";
        coords = String.format("%.0f %.0f %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ());
        double dx = mc.player.getX() - mc.player.lastX, dz = mc.player.getZ() - mc.player.lastZ;
        speed = String.format("%.1f б/с", Math.sqrt(dx * dx + dz * dz) * 20);
        ping = (entry == null ? "-" : entry.getLatency()) + " MS";
    }

    private static void arrayList(DrawContext c, MinecraftClient mc) {
        TextRenderer font = mc.textRenderer;
        if (Modules.consumeDirty()) {
            listed.clear();
            for (Module m : Modules.ALL) {
                if (m.enabled() && m.category != Module.Category.HUD) listed.add(m);
            }
            listed.sort(Comparator.comparingInt((Module m) -> Draw.width(font, m.name)).reversed());
        }
        int right = c.getScaledWindowWidth() - 3;
        int y = 3;
        for (int i = 0; i < listed.size(); i++) {
            Module m = listed.get(i);
            if (!m.active(mc)) continue;
            int w = Draw.width(font, m.name) + 8;
            Draw.round(c, right - w, y, w, 11, 3, Draw.HUD);
            c.fill(right - 2, y + 2, right - 1, y + 9, Draw.ACCENT);
            Draw.text(c, font, m.name, right - w + 4, y + 2, Draw.TEXT);
            y += 12;
        }
    }

    private static void targetHud(DrawContext c, MinecraftClient mc) {
        LivingEntity mob = Modules.focused(mc);
        if (mob == null && !editing()) return;
        TextRenderer font = mc.textRenderer;
        String name = mob == null ? "Target" : mob.getName().getString();
        float health = mob == null ? 20f : mob.getHealth();
        float max = mob == null ? 20f : Math.max(1f, mob.getMaxHealth());
        float part = Math.max(0f, Math.min(1f, health / max));
        String hp = String.format("%.1f HP", health);
        Element e = TARGET;
        e.w = Math.max(132, Draw.width(font, name) + Draw.width(font, hp) + 24);
        e.begin(c);
        Draw.round(c, 0, 0, e.w, e.h, 7, Draw.HUD);
        Draw.text(c, font, name, 8, 5, Draw.TEXT);
        Draw.text(c, font, hp, e.w - 8 - Draw.width(font, hp), 5, Draw.ACCENT);
        if (mob != null) {
            int x = 8;
            for (EquipmentSlot slot : TARGET_SLOTS) {
                ItemStack stack = mob.getEquippedStack(slot);
                if (stack.isEmpty()) continue;
                Draw.item(c, stack, x, 16, 0.7f);
                x += 14;
            }
        }
        Draw.round(c, 8, 29, e.w - 16, 3, 1, Draw.CHIP);
        Draw.round(c, 8, 29, (int) ((e.w - 16) * part), 3, 1, Draw.ACCENT);
        e.end(c);
    }

    /** Two rings of dots orbiting the target, drawn in screen space. */
    private static void targetEsp(DrawContext c, MinecraftClient mc, float tickProgress) {
        LivingEntity mob = Modules.focused(mc);
        if (mob == null) return;
        Camera camera = mc.gameRenderer.getCamera();
        float fov = ((GameRendererInvoker) mc.gameRenderer).vorust$getFov(camera, tickProgress, true);
        Vec3d eye = camera.getCameraPos();
        Vec3d pos = mob.getLerpedPos(tickProgress);
        double radius = Modules.TARGET_ESP.settings.get(0).get();
        double time = (System.currentTimeMillis() % 1_000_000) / 1000.0 * Modules.TARGET_ESP.settings.get(1).get();
        double middle = mob.getHeight() / 2.0;
        int width = c.getScaledWindowWidth(), height = c.getScaledWindowHeight();
        for (int ring = 0; ring < 2; ring++) {
            double direction = ring == 0 ? 1 : -1;
            for (int i = 0; i < 14; i++) {
                double angle = direction * (time - i * 0.14) + ring * Math.PI;
                double dy = middle + Math.sin(time * 0.8 + ring * Math.PI) * middle * 0.8;
                if (!Projection.project(pos.x + Math.cos(angle) * radius - eye.x, pos.y + dy - eye.y,
                        pos.z + Math.sin(angle) * radius - eye.z, camera.getYaw(), camera.getPitch(),
                        fov, width, height, point)) continue;
                int size = i < 5 ? 2 : 1;
                int color = i < 5 ? Draw.ACCENT : Draw.LIGHT;
                int x = (int) point[0], y = (int) point[1];
                c.fill(x - size, y - size, x + size, y + size, color);
            }
        }
    }
}
