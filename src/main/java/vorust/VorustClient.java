package vorust;

import vorust.gui.ClickGui;
import vorust.gui.Hud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class VorustClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("vorust");
    private static boolean loaded;

    @Override
    public void onInitializeClient() {
        KeyBinding openGui = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.vorust.gui",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.create(Identifier.of("vorust", "main"))));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            // Options are not ready during mod init, so the config is applied on the first tick.
            if (!loaded) {
                Config.load();
                loaded = true;
            }
            while (openGui.wasPressed()) {
                if (mc.currentScreen == null) mc.setScreen(new ClickGui(null));
            }
            Modules.tick(mc);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            if (!loaded) return;
            Config.save();
            // Restore the video options before the game writes them to disk.
            Modules.FPS_BOOST.setEnabled(false);
            mc.options.write();
        });

        HudElementRegistry.addLast(Identifier.of("vorust", "hud"),
                (context, ticks) -> Hud.render(context, ticks.getTickProgress(false)));

        ClientSendMessageEvents.ALLOW_CHAT.register(message -> !Commands.handle(message));

        // HUD blocks can be moved and resized while the chat is open.
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> !Hud.press(
                    mc.mouse.getScaledX(mc.getWindow()), mc.mouse.getScaledY(mc.getWindow())));
            ScreenMouseEvents.allowMouseRelease(screen).register((s, click) -> !Hud.release());
            ScreenEvents.remove(screen).register(s -> {
                Hud.release();
                Config.save();
            });
        });

        // Touch screens have no Right Shift, so the pause menu gets a button too.
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (screen instanceof GameMenuScreen) {
                Screens.getButtons(screen).add(ButtonWidget
                        .builder(Text.literal("VorustClient"), b -> mc.setScreen(new ClickGui(screen)))
                        .dimensions(6, 6, 90, 20)
                        .build());
            }
        });
    }
}
