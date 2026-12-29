package vorust.math;

/** Minecraft axes: Y up, yaw 0 looks to +Z, positive pitch looks down. Angles in degrees. */
public final class Projection {
    private Projection() {}

    /**
     * Projects a point given relative to the camera into GUI coordinates.
     * Writes x, y into out and returns false when the point is behind the camera.
     */
    public static boolean project(double dx, double dy, double dz, float yaw, float pitch,
                                  float verticalFov, int width, int height, float[] out) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        double sy = Math.sin(y), cy = Math.cos(y), sp = Math.sin(p), cp = Math.cos(p);
        double forward = -sy * cp * dx - sp * dy + cy * cp * dz;
        if (forward < 0.1) return false;
        double right = -cy * dx - sy * dz;
        double up = -sy * sp * dx + cp * dy + cy * sp * dz;
        double scale = height / 2.0 / Math.tan(Math.toRadians(verticalFov) / 2.0);
        out[0] = (float) (width / 2.0 + right / forward * scale);
        out[1] = (float) (height / 2.0 - up / forward * scale);
        return true;
    }
}
