package vorust;

public final class Setting {
    /** Stable config key. */
    public final String name;
    /** Label shown in the menu. */
    public final String title;
    public final float min, max, step;
    public final boolean toggle;
    /** Names of the values of a list setting, null for numbers and toggles. */
    public final String[] options;
    private float value;

    private Setting(String name, String title, float value, float min, float max, float step,
                    boolean toggle, String[] options) {
        this.name = name;
        this.title = title;
        this.value = value;
        this.min = min;
        this.max = max;
        this.step = step;
        this.toggle = toggle;
        this.options = options;
    }

    public static Setting number(String name, String title, float value, float min, float max, float step) {
        return new Setting(name, title, value, min, max, step, false, null);
    }

    public static Setting flag(String name, String title, boolean value) {
        return new Setting(name, title, value ? 1 : 0, 0, 1, 1, true, null);
    }

    public static Setting choice(String name, String title, String... options) {
        return new Setting(name, title, 0, 0, options.length - 1, 1, false, options);
    }

    public float get() { return value; }

    public boolean on() { return value > 0.5f; }

    public void set(float v) {
        if (Float.isNaN(v)) return;
        float snapped = min + Math.round((v - min) / step) * step;
        value = Math.max(min, Math.min(max, snapped));
    }
}
