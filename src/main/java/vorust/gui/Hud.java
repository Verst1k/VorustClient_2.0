package vorust.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.MobEntity;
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
        int w, h;

        private Element(String id, int x, int y, int w, int h) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }

        /** Keeps the block on screen after a resize or when its content grows. */
        private void clamp(DrawContext c) {
            x = Math.max(0, Math.min(x, c.getScaledWindowWidth() - w));
            y = Math.max(0, Math.min(y, c.getScaledWindowHeight() - h));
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
    public static final List<Element> ELEMENTS =
            List.of(WATERMARK, INFO, KEYS, POTION, ARMOR, COOLDOWN, TARGET, INVENTORY);

    /** One line of a list block: optional icons, label and a value chip. */
    private record Row(String name, String value, ItemStack item, Identifier sprite) {}

    private static final EquipmentSlot[] ARMOR_SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final EquipmentSlot[] TARGET_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
    private static final List<Module> listed = new ArrayList<>();
    private static final float[] point = new float[2];
    private static String fps = "", coords = "", ping = "";
    private static long nextText;

    public static void render(DrawContext c, float tickProgress) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.options.hudHidden) return;
        TextRenderer font = mc.textRenderer;
        refreshText(mc);

        if (Modules.TARGET_ESP.active(mc)) targetEsp(c, mc, tickProgress);

        boolean editing = mc.currentScreen instanceof ClickGui;
        if (Modules.WATERMARK.enabled()) watermark(c, font);
        if (Modules.INFO.enabled()) {
            INFO.w = font.getWidth(coords) + 18;
            INFO.clamp(c);
            Draw.round(c, INFO.x, INFO.y, INFO.w, INFO.h, 6, Draw.HUD);
            Draw.round(c, INFO.x + 4, INFO.y + 5, 5, 5, 2, Draw.ACCENT);
            Draw.text(c, font, coords, INFO.x + 13, INFO.y + 4, Draw.TEXT);
        }
        if (Modules.KEYBINDS.enabled()) list(c, font, KEYS, "Keybinds", keyRows(), editing);
        if (Modules.POTIONS.enabled()) list(c, font, POTION, "Potions", potionRows(mc), editing);
        if (Modules.COOLDOWNS.enabled()) list(c, font, COOLDOWN, "Cooldowns", cooldownRows(mc, tickProgress), editing);
        if (Modules.ARMOR_HUD.enabled()) armor(c, mc, editing);
        if (Modules.INVENTORY.enabled()) inventory(c, mc);
        if (Modules.TARGET_HUD.active(mc)) targetHud(c, mc);
        if (Modules.ARRAY_LIST.enabled()) arrayList(c, mc);
    }

    private static void watermark(DrawContext c, TextRenderer font) {
        Element e = WATERMARK;
        String[] parts = {"VorustClient", fps, ping};
        int width = 6;
        for (String part : parts) width += font.getWidth(part) + 17;
        e.w = width;
        e.clamp(c);
        Draw.round(c, e.x, e.y, e.w, e.h, 6, Draw.HUD);
        int x = e.x + 5;
        for (String part : parts) {
            Draw.round(c, x, e.y + 3, 9, 9, 3, Draw.CHIP);
            Draw.round(c, x + 3, e.y + 6, 3, 3, 1, Draw.ACCENT);
            Draw.text(c, font, part, x + 12, e.y + 4, Draw.TEXT);
            x += font.getWidth(part) + 17;
        }
    }

    /** Title pill with a body under it. */
    private static void list(DrawContext c, TextRenderer font, Element e, String title, List<Row> rows, boolean editing) {
        if (rows.isEmpty() && !editing) return;
        int width = font.getWidth(title) + 40;
        for (Row row : rows) {
            int icons = (row.item() == null ? 0 : 12) + (row.sprite() == null ? 0 : 12);
            width = Math.max(width, icons + font.getWidth(row.name()) + font.getWidth(row.value()) + 30);
        }
        e.w = width;
        e.h = 16 + (rows.isEmpty() ? 0 : rows.size() * 13 + 5);
        e.clamp(c);
        int titleWidth = font.getWidth(title) + 16;
        int titleX = e.x + (e.w - titleWidth) / 2;
        Draw.round(c, titleX, e.y, titleWidth, 14, 5, Draw.HUD);
        Draw.text(c, font, title, titleX + 8, e.y + 3, Draw.TEXT);
        if (rows.isEmpty()) return;
        Draw.round(c, e.x, e.y + 16, e.w, e.h - 16, 6, Draw.HUD);
        int y = e.y + 19;
        for (Row row : rows) {
            int x = e.x + 6;
            if (row.item() != null) {
                Draw.item(c, row.item(), x, y + 1, 0.6f);
                x += 12;
            }
            if (row.sprite() != null) {
                c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, row.sprite(), x, y + 1, 9, 9);
                x += 12;
            }
            Draw.text(c, font, row.name(), x, y + 2, Draw.TEXT);
            int valueWidth = font.getWidth(row.value()) + 8;
            Draw.round(c, e.x + e.w - valueWidth - 4, y, valueWidth, 11, 3, Draw.CHIP);
            Draw.text(c, font, row.value(), e.x + e.w - valueWidth, y + 2, Draw.ACCENT);
            y += 13;
        }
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
        int y = ARMOR.y;
        boolean any = false;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = mc.player.getEquippedStack(slot);
            if (stack.isEmpty()) continue;
            Draw.item(c, stack, ARMOR.x, y, 0.7f);
            if (stack.isDamageable()) {
                Draw.text(c, mc.textRenderer, String.valueOf(stack.getMaxDamage() - stack.getDamage()),
                        ARMOR.x + 14, y + 2, Draw.TEXT);
            }
            y += 13;
            any = true;
        }
        if (!any && editing) Draw.text(c, mc.textRenderer, "Armor", ARMOR.x, ARMOR.y, Draw.MUTED);
    }

    private static void inventory(DrawContext c, MinecraftClient mc) {
        Element e = INVENTORY;
        e.clamp(c);
        Draw.round(c, e.x, e.y, e.w, e.h, 6, Draw.HUD);
        for (int slot = 9; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isEmpty()) continue;
            int x = e.x + 3 + (slot - 9) % 9 * 16;
            int y = e.y + 2 + (slot - 9) / 9 * 16;
            c.drawItem(stack, x, y);
            c.drawStackOverlay(mc.textRenderer, stack, x, y);
        }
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
        ping = (entry == null ? "-" : entry.getLatency()) + " MS";
    }

    private static void arrayList(DrawContext c, MinecraftClient mc) {
        TextRenderer font = mc.textRenderer;
        if (Modules.consumeDirty()) {
            listed.clear();
            for (Module m : Modules.ALL) {
                if (m.enabled() && m.category != Module.Category.HUD) listed.add(m);
            }
            listed.sort(Comparator.comparingInt((Module m) -> font.getWidth(m.name)).reversed());
        }
        int right = c.getScaledWindowWidth() - 3;
        int y = 3;
        for (int i = 0; i < listed.size(); i++) {
            Module m = listed.get(i);
            if (!m.active(mc)) continue;
            int w = font.getWidth(m.name) + 8;
            Draw.round(c, right - w, y, w, 11, 3, Draw.HUD);
            c.fill(right - 2, y + 2, right - 1, y + 9, Draw.ACCENT);
            Draw.text(c, font, m.name, right - w + 4, y + 2, Draw.TEXT);
            y += 12;
        }
    }

    private static void targetHud(DrawContext c, MinecraftClient mc) {
        MobEntity mob = Modules.focusedMob(mc);
        if (mob == null && !(mc.currentScreen instanceof ClickGui)) return;
        TextRenderer font = mc.textRenderer;
        String name = mob == null ? "Target" : mob.getName().getString();
        float health = mob == null ? 20f : mob.getHealth();
        float max = mob == null ? 20f : Math.max(1f, mob.getMaxHealth());
        float part = Math.max(0f, Math.min(1f, health / max));
        String hp = String.format("%.1f HP", health);
        Element e = TARGET;
        e.w = Math.max(132, font.getWidth(name) + font.getWidth(hp) + 24);
        e.clamp(c);
        Draw.round(c, e.x, e.y, e.w, e.h, 7, Draw.HUD);
        Draw.text(c, font, name, e.x + 8, e.y + 5, Draw.TEXT);
        Draw.text(c, font, hp, e.x + e.w - 8 - font.getWidth(hp), e.y + 5, Draw.ACCENT);
        if (mob != null) {
            int x = e.x + 8;
            for (EquipmentSlot slot : TARGET_SLOTS) {
                ItemStack stack = mob.getEquippedStack(slot);
                if (stack.isEmpty()) continue;
                Draw.item(c, stack, x, e.y + 16, 0.7f);
                x += 14;
            }
        }
        Draw.round(c, e.x + 8, e.y + 29, e.w - 16, 3, 1, Draw.CHIP);
        Draw.round(c, e.x + 8, e.y + 29, (int) ((e.w - 16) * part), 3, 1, Draw.ACCENT);
    }

    /** Two rings of dots orbiting the target, drawn in screen space. */
    private static void targetEsp(DrawContext c, MinecraftClient mc, float tickProgress) {
        MobEntity mob = Modules.focusedMob(mc);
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
                int color = i < 5 ? Draw.ACCENT : 0xFFFFC08A;
                int x = (int) point[0], y = (int) point[1];
                c.fill(x - size, y - size, x + size, y + size, color);
            }
        }
    }
}
