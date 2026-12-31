package vorust;

import net.minecraft.client.MinecraftClient;

/** Visual nick: the account name and what the server receives stay unchanged. */
public final class Nick {
    private Nick() {}

    public static String value = "";

    public static boolean valid(String nick) {
        return nick.matches("[A-Za-z0-9_А-Яа-яЁё]{1,16}");
    }

    public static String apply(String text) {
        if (value.isEmpty()) return text;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getSession() == null) return text;
        String real = mc.getSession().getUsername();
        return real.isEmpty() || !text.contains(real) ? text : text.replace(real, value);
    }
}
