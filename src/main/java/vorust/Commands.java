package vorust;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/** Chat commands that start with a dot. They are never sent to the server. */
public final class Commands {
    private Commands() {}

    /** Returns true when the message was a client command. */
    public static boolean handle(String message) {
        String[] args = message.trim().split("\\s+");
        switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
            case ".cfg" -> cfg(args);
            case ".nick" -> nick(args);
            case ".help" -> say(".cfg save|load|delete <имя>, .cfg list, .nick <ник>|reset");
            default -> { return false; }
        }
        return true;
    }

    private static void cfg(String[] args) {
        String action = args.length > 1 ? args[1].toLowerCase(java.util.Locale.ROOT) : "";
        if (action.equals("list")) {
            var names = Config.profiles();
            say(names.isEmpty() ? "Конфигов пока нет" : "Конфиги: " + String.join(", ", names));
            return;
        }
        if (args.length != 3 || !args[2].matches("[A-Za-z0-9_-]{1,32}")) {
            say("Использование: .cfg save|load|delete <имя> (латиница, цифры, _ и -)");
            return;
        }
        String name = args[2];
        switch (action) {
            case "save" -> say(Config.saveProfile(name) ? "Конфиг " + name + " сохранён" : "Не удалось сохранить " + name);
            case "load" -> say(Config.loadProfile(name) ? "Конфиг " + name + " загружен" : "Конфиг " + name + " не найден");
            case "delete" -> say(Config.deleteProfile(name) ? "Конфиг " + name + " удалён" : "Конфиг " + name + " не найден");
            default -> say("Использование: .cfg save|load|delete <имя>, .cfg list");
        }
    }

    private static void nick(String[] args) {
        if (args.length == 2 && args[1].equalsIgnoreCase("reset")) {
            Nick.value = "";
            say("Ник восстановлен");
        } else if (args.length == 2 && Nick.valid(args[1])) {
            Nick.value = args[1];
            say("Теперь у тебя на экране ник " + args[1] + " (другие видят настоящий)");
        } else {
            say("Использование: .nick <до 16 букв, цифр или _> либо .nick reset");
            return;
        }
        Config.save();
    }

    private static void say(String text) {
        MinecraftClient.getInstance().inGameHud.getChatHud().addMessage(Text.literal("[Vorust] " + text));
    }
}
