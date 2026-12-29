package vorust;

import vorust.gui.Hud;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
    private Config() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("vorust.properties");
    }

    public static void load() {
        Properties p = new Properties();
        if (Files.exists(file())) {
            try (InputStream in = Files.newInputStream(file())) {
                p.load(in);
            } catch (IOException | IllegalArgumentException e) {
                VorustClient.LOG.warn("Config not read: {}", e.toString());
            }
        }
        for (Module m : Modules.ALL) {
            boolean defaultOn = m.category == Module.Category.HUD;
            m.setEnabled(Boolean.parseBoolean(p.getProperty(m.name, String.valueOf(defaultOn))));
            number(p, m.name + ".key", v -> m.key = (int) v);
            for (Setting s : m.settings) {
                number(p, m.name + "." + s.name, s::set);
            }
        }
        for (Hud.Element e : Hud.ELEMENTS) {
            number(p, "pos." + e.id + ".x", v -> e.x = (int) v);
            number(p, "pos." + e.id + ".y", v -> e.y = (int) v);
        }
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
        Properties p = new Properties();
        for (Module m : Modules.ALL) {
            p.setProperty(m.name, String.valueOf(m.enabled()));
            p.setProperty(m.name + ".key", String.valueOf(m.key));
            for (Setting s : m.settings) p.setProperty(m.name + "." + s.name, String.valueOf(s.get()));
        }
        for (Hud.Element e : Hud.ELEMENTS) {
            p.setProperty("pos." + e.id + ".x", String.valueOf(e.x));
            p.setProperty("pos." + e.id + ".y", String.valueOf(e.y));
        }
        try (OutputStream out = Files.newOutputStream(file())) {
            p.store(out, "VorustClient");
        } catch (IOException e) {
            VorustClient.LOG.warn("Config not saved: {}", e.toString());
        }
    }
}
