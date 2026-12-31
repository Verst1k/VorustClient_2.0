package vorust;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;

public class Module {
    public enum Category { COMBAT("Combat"), MOVEMENT("Movement"), PLAYER("Player"), RENDER("Render"), HUD("HUD"), CLIENT("Client");
        public final String title;
        Category(String title) { this.title = title; }
    }

    public final String name;
    public final Category category;
    public final List<Setting> settings;
    /** Russian description shown on the card. */
    public String description = "";
    /** False for a module that only holds settings. */
    public boolean toggleable = true;
    /** Works only in a singleplayer world that is not opened to LAN. */
    public final boolean singleplayerOnly;
    private boolean enabled;
    /** GLFW key code that toggles the module, 0 when unbound. */
    public int key;
    boolean keyDown;

    public Module(String name, Category category, boolean singleplayerOnly, Setting... settings) {
        this.name = name;
        this.category = category;
        this.singleplayerOnly = singleplayerOnly;
        this.settings = new ArrayList<>(List.of(settings));
    }

    public boolean enabled() { return enabled; }

    public boolean active(MinecraftClient mc) {
        return enabled && (!singleplayerOnly || Gate.singleplayer(mc));
    }

    public void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (value) onEnable(mc); else onDisable(mc);
        Modules.markDirty();
    }

    protected void onEnable(MinecraftClient mc) {}
    protected void onDisable(MinecraftClient mc) {}
    protected void tick(MinecraftClient mc) {}
}
