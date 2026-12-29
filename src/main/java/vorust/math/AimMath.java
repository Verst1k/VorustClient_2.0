package vorust.math;

public final class AimMath {
    private AimMath() {}

    public static float wrap(float degrees) {
        float d = degrees % 360f;
        if (d >= 180f) d -= 360f;
        if (d < -180f) d += 360f;
        return d;
    }

    public static float yawTo(double dx, double dz) {
        return wrap((float) Math.toDegrees(Math.atan2(dz, dx)) - 90f);
    }

    public static float pitchTo(double dx, double dy, double dz) {
        return (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
    }

    /** Moves current toward target along the shortest arc by at most maxStep degrees. */
    public static float approach(float current, float target, float maxStep) {
        float delta = wrap(target - current);
        return current + Math.max(-maxStep, Math.min(maxStep, delta));
    }
}
