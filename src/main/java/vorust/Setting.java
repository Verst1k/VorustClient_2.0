package vorust;

public final class Setting {
    public final String name;
    public final float min, max, step;
    public final boolean toggle;
    private float value;

    private Setting(String name, float value, float min, float max, float step, boolean toggle) {
        this.name = name;
        this.value = value;
        this.min = min;
        this.max = max;
        this.step = step;
        this.toggle = toggle;
    }

    public static Setting number(String name, float value, float min, float max, float step) {
        return new Setting(name, value, min, max, step, false);
    }

    public static Setting flag(String name, boolean value) {
        return new Setting(name, value ? 1 : 0, 0, 1, 1, true);
    }

    public float get() { return value; }

    public boolean on() { return value > 0.5f; }

    public void set(float v) {
        if (Float.isNaN(v)) return;
        float snapped = min + Math.round((v - min) / step) * step;
        value = Math.max(min, Math.min(max, snapped));
    }
}
