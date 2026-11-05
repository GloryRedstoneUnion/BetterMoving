package dev.bettermoving.physics;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class BoatPlayerControlPolicy {
    private BoatPlayerControlPolicy() {
    }

    public static Vec3d paddleAcceleration(
            float yaw, boolean left, boolean right, boolean forward, boolean back) {
        double sideways = (left ? 1.0 : 0.0) - (right ? 1.0 : 0.0);
        double ahead = (forward ? 1.0 : 0.0) - (back ? 1.0 : 0.0);
        double scale = 0.04F / Math.max(1.0, Math.hypot(sideways, ahead));
        // Preserve vanilla reverse propulsion, but give strafing full forward propulsion.
        if (ahead < 0.0) {
            ahead *= 0.125;
        }
        float radians = yaw * ((float) Math.PI / 180.0F);
        double sin = MathHelper.sin(radians);
        double cos = MathHelper.cos(radians);
        return new Vec3d((sideways * cos - ahead * sin) * scale, 0.0,
                (ahead * cos + sideways * sin) * scale);
    }

    public static double nextJumpVelocity(double velocity) {
        return (velocity - 0.08) * 0.98F;
    }
}
