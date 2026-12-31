package vorust;

import vorust.Module.Category;
import vorust.math.AimMath;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

public final class Modules {
    private Modules() {}

    public static final KillAura KILL_AURA = new KillAura();

    public static final Module TARGET_ESP = new Module("TargetESP", Category.RENDER, true,
            Setting.number("Radius", "Радиус", 0.8f, 0.4f, 1.5f, 0.1f),
            Setting.number("Speed", "Скорость", 2f, 0.5f, 6f, 0.5f));

    public static final Module AUTO_SPRINT = new Module("AutoSprint", Category.MOVEMENT, false) {
        @Override protected void tick(MinecraftClient mc) {
            mc.options.sprintKey.setPressed(mc.currentScreen == null);
        }
        @Override protected void onDisable(MinecraftClient mc) {
            mc.options.sprintKey.setPressed(false);
        }
    };

    public static final Module AUTO_RESPAWN = new Module("AutoRespawn", Category.PLAYER, false) {
        @Override protected void tick(MinecraftClient mc) {
            if (mc.player.isDead()) {
                mc.player.requestRespawn();
                mc.setScreen(null);
            }
        }
    };

    public static final Module FULLBRIGHT = new Module("Fullbright", Category.RENDER, false) {
        private boolean added;

        @Override protected void tick(MinecraftClient mc) {
            if (mc.player.getStatusEffect(StatusEffects.NIGHT_VISION) == null) {
                mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, -1, 0, false, false, false));
                added = true;
            }
        }
        @Override protected void onDisable(MinecraftClient mc) {
            if (added && mc.player != null) mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            added = false;
        }
    };

    public static final Module FPS_BOOST = new Module("FPSBoost", Category.RENDER, false) {
        private ParticlesMode particles;
        private Boolean shadows;

        @Override protected void tick(MinecraftClient mc) {
            if (particles == null) {
                particles = mc.options.getParticles().getValue();
                shadows = mc.options.getEntityShadows().getValue();
                mc.options.getParticles().setValue(ParticlesMode.MINIMAL);
                mc.options.getEntityShadows().setValue(false);
            }
        }
        @Override protected void onDisable(MinecraftClient mc) {
            if (particles == null) return;
            mc.options.getParticles().setValue(particles);
            mc.options.getEntityShadows().setValue(shadows);
            particles = null;
        }
    };

    public static final Module WATERMARK = new Module("Watermark", Category.HUD, false);
    public static final Module ARRAY_LIST = new Module("ArrayList", Category.HUD, false);
    public static final Module INFO = new Module("Info", Category.HUD, false);
    public static final Module TARGET_HUD = new Module("TargetHUD", Category.HUD, true);
    public static final Module ARMOR_HUD = new Module("ArmorHUD", Category.HUD, false);
    public static final Module KEYBINDS = new Module("Keybinds", Category.HUD, false);
    public static final Module POTIONS = new Module("Potions", Category.HUD, false);
    public static final Module COOLDOWNS = new Module("Cooldowns", Category.HUD, false);
    public static final Module INVENTORY = new Module("Inventory", Category.HUD, false);

    public static final Module KEYSTROKES = new Module("Keystrokes", Category.HUD, false);

    public static final Module INTERFACE = new Module("Interface", Category.CLIENT, false,
            Setting.choice("Theme", "Тема", "Orange", "Purple", "Blue", "Green", "Mono"),
            Setting.flag("SmoothFont", "Плавный шрифт", true));

    public static final List<Module> ALL = List.of(KILL_AURA, AUTO_SPRINT, AUTO_RESPAWN,
            TARGET_ESP, FULLBRIGHT, FPS_BOOST, WATERMARK, ARRAY_LIST, INFO, TARGET_HUD, ARMOR_HUD,
            KEYBINDS, POTIONS, COOLDOWNS, INVENTORY, KEYSTROKES, INTERFACE);

    static {
        INTERFACE.toggleable = false;
        describe(KILL_AURA, "Бьёт мобов и ботов в одиночном мире");
        describe(TARGET_ESP, "Кольца вокруг цели");
        describe(AUTO_SPRINT, "Бег без зажатой кнопки");
        describe(AUTO_RESPAWN, "Мгновенное возрождение");
        describe(FULLBRIGHT, "Видно в темноте");
        describe(FPS_BOOST, "Меньше частиц и теней");
        describe(WATERMARK, "Название, FPS и пинг");
        describe(ARRAY_LIST, "Список включённых модулей");
        describe(INFO, "Координаты и скорость");
        describe(TARGET_HUD, "Здоровье и броня цели");
        describe(ARMOR_HUD, "Прочность брони");
        describe(KEYBINDS, "Назначенные клавиши");
        describe(POTIONS, "Активные эффекты");
        describe(COOLDOWNS, "Перезарядка предметов");
        describe(INVENTORY, "Содержимое инвентаря");
        describe(KEYSTROKES, "Нажатые кнопки движения");
        describe(INTERFACE, "Оформление. Ник: .nick в чате");
    }

    private static void describe(Module m, String text) { m.description = text; }

    private static boolean dirty = true;

    public static void markDirty() { dirty = true; }

    /** True once after any module was toggled; the HUD uses it to re-sort its list. */
    public static boolean consumeDirty() {
        boolean was = dirty;
        dirty = false;
        return was;
    }

    public static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) {
            KILL_AURA.target = null;
            return;
        }
        for (int i = 0; i < ALL.size(); i++) {
            Module m = ALL.get(i);
            boolean down = m.key > 0 && InputUtil.isKeyPressed(mc.getWindow(), m.key);
            if (down && !m.keyDown && mc.currentScreen == null) m.setEnabled(!m.enabled());
            m.keyDown = down;
            if (m.active(mc)) m.tick(mc);
        }
        if (!KILL_AURA.active(mc)) KILL_AURA.target = null;
    }

    /** Shown in TargetHUD and TargetESP: the KillAura target, else whatever is under the crosshair. */
    public static LivingEntity focused(MinecraftClient mc) {
        LivingEntity t = KILL_AURA.target;
        if (t != null && t.isAlive()) return t;
        Entity looked = mc.targetedEntity;
        return looked instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    public static final class KillAura extends Module {
        private final Setting range = Setting.number("Range", "Дистанция", 3f, 2f, 3f, 0.1f);
        private final Setting fov = Setting.number("FOV", "Угол обзора", 180f, 30f, 360f, 10f);
        private final Setting turn = Setting.number("Turn deg/tick", "Поворот °/тик", 40f, 5f, 90f, 5f);
        private final Setting passive = Setting.flag("Animals", "Животные", false);
        private final Setting bots = Setting.flag("Players", "Боты-игроки", true);
        private final Setting crits = Setting.flag("Crits", "Только криты", false);
        LivingEntity target;

        private KillAura() {
            super("KillAura", Category.COMBAT, true);
            settings.add(range);
            settings.add(fov);
            settings.add(turn);
            settings.add(passive);
            settings.add(bots);
            settings.add(crits);
        }

        @Override protected void tick(MinecraftClient mc) {
            ClientPlayerEntity player = mc.player;
            if (mc.currentScreen != null || !mc.isWindowFocused() || !player.isAlive() || player.isSpectator()) {
                target = null;
                return;
            }
            target = find(mc);
            if (target == null) return;

            Vec3d eye = player.getEyePos();
            Vec3d aim = target.getBoundingBox().getCenter();
            float wantYaw = AimMath.yawTo(aim.x - eye.x, aim.z - eye.z);
            float wantPitch = AimMath.pitchTo(aim.x - eye.x, aim.y - eye.y, aim.z - eye.z);
            float yaw = AimMath.approach(player.getYaw(), wantYaw, turn.get());
            float pitch = AimMath.approach(player.getPitch(), wantPitch, turn.get());
            player.setYaw(yaw);
            player.setPitch(Math.max(-90f, Math.min(90f, pitch)));

            boolean onTarget = Math.abs(AimMath.wrap(wantYaw - yaw)) < 10f && Math.abs(wantPitch - pitch) < 15f;
            // A critical hit needs a falling player who is not in water, climbing or riding.
            boolean crit = !player.isOnGround() && player.fallDistance > 0 && !player.isClimbing()
                    && !player.isTouchingWater() && !player.hasVehicle();
            if (onTarget && (!crits.on() || crit) && player.getAttackCooldownProgress(0.5f) >= 1f) {
                mc.interactionManager.attackEntity(player, target);
                player.swingHand(Hand.MAIN_HAND);
            }
        }

        private LivingEntity find(MinecraftClient mc) {
            ClientPlayerEntity player = mc.player;
            Vec3d eye = player.getEyePos();
            double best = range.get() * range.get();
            LivingEntity found = null;
            for (Entity e : mc.world.getEntities()) {
                if (!(e instanceof LivingEntity living) || !allowed(mc, living)) continue;
                Vec3d c = living.getBoundingBox().getCenter();
                double d = eye.squaredDistanceTo(c);
                if (d > best || !player.canSee(living)) continue;
                float off = Math.abs(AimMath.wrap(AimMath.yawTo(c.x - eye.x, c.z - eye.z) - player.getYaw()));
                if (off > fov.get() / 2f) continue;
                best = d;
                found = living;
            }
            return found;
        }

        /** Players count only in a closed singleplayer world, where every other player is a bot. */
        private boolean allowed(MinecraftClient mc, LivingEntity e) {
            if (!e.isAlive() || e == mc.player) return false;
            if (e instanceof PlayerEntity other) {
                return bots.on() && Gate.singleplayer(mc) && !other.isCreative() && !other.isSpectator();
            }
            return e instanceof MobEntity && (e instanceof Monster || passive.on());
        }
    }
}
