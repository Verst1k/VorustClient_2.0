package vorust;

import net.minecraft.client.MinecraftClient;

public final class Gate {
    private Gate() {}

    public static boolean singleplayer(MinecraftClient mc) {
        return mc.isInSingleplayer() && mc.getServer() != null && !mc.getServer().isRemote();
    }
}
