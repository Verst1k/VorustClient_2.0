package vorust;

import vorust.gui.Hud;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
    private Config() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("vorust.properties");
    }

    private static Path profile(String name) {
        return FabricLoader.getInstance().getConfigDir().resolve("vorust").resolve(name + ".cfg");
    }

    public static void load() {
        apply(read(file()));
    }

    public static boolean loadProfile(String name) {
        if (!Files.exists(profile(name))) return false;
        apply(read(profile(name)));
        save();
        return true;
    }

    public static boolean saveProfile(String name) {
        return write(profile(name));
    }

    public static boolean deleteProfile(String name) {
        try {
            return Files.deleteIfExists(profile(name));
        } catch (IOException e) {
            VorustClient.LOG.warn("Config not deleted: {}", e.toString());
            return false;
        }
    }

    public static List<String> profiles() {
        Path dir = profile("x").getParent();
        if (!Files.isDirectory(dir)) return List.of();
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(".cfg"))
                    .map(n -> n.substring(0, n.length() - 4)).sorted().toList();
        } catch (IOException e) {
            VorustClient.LOG.warn("Configs not listed: {}", e.toString());
            return List.of();
        }
    }

    private static Properties read(Path path) {
        Properties p = new Properties();
        if (Files.exists(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                p.load(in);
            } catch (IOException | IllegalArgumentException e) {
                VorustClient.LOG.warn("Config not read: {}", e.toString());
            }
        }
        return p;
    }

    private static void apply(Properties p) {
        for (Module m : Modules.ALL) {
            boolean defaultOn = m.category == Module.Category.HUD;
            if (m.toggleable) {
                m.setEnabled(Boolean.parseBoolean(p.getProperty(m.name, String.valueOf(defaultOn))));
            }
            number(p, m.name + ".key", v -> m.key = (int) v);
            for (Setting s : m.settings) {
                number(p, m.name + "." + s.name, s::set);
            }
        }
        for (Hud.Element e : Hud.ELEMENTS) {
            number(p, "pos." + e.id + ".x", v -> e.x = (int) v);
            number(p, "pos." + e.id + ".y", v -> e.y = (int) v);
            number(p, "pos." + e.id + ".scale", e::setScale);
        }
        String nick = p.getProperty("nick", "");
        Nick.value = Nick.valid(nick) ? nick : "";
    }

    private interface FloatSink { void accept(float v); }

    private static void number(Properties p, String key, FloatSink sink) {
        String text = p.getProperty(key);
        if (text == null) return;
        try {
            sink.accept(Float.parseFloat(text));
        } catch (NumberFormatException e) {
            VorustClient.LOG.warn("Bad config value {}={}", key, text);
        }
    }

    public static void save() {
        write(file());
    }

    private static boolean write(Path path) {
        Properties p = new Properties();
        for (Module m : Modules.ALL) {
            p.setProperty(m.name, String.valueOf(m.enabled()));
            p.setProperty(m.name + ".key", String.valueOf(m.key));
            for (Setting s : m.settings) p.setProperty(m.name + "." + s.name, String.valueOf(s.get()));
        }
        for (Hud.Element e : Hud.ELEMENTS) {
            p.setProperty("pos." + e.id + ".x", String.valueOf(e.x));
            p.setProperty("pos." + e.id + ".y", String.valueOf(e.y));
            p.setProperty("pos." + e.id + ".scale", String.valueOf(e.scale));
        }
        p.setProperty("nick", Nick.value);
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                p.store(out, "VorustClient");
            }
            return true;
        } catch (IOException e) {
            VorustClient.LOG.warn("Config not saved: {}", e.toString());
            return false;
        }
    }
}
