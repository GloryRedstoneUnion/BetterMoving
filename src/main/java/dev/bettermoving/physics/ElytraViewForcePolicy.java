package dev.bettermoving.physics;

import net.minecraft.util.math.Vec3d;

/** Reorients the calculated Elytra velocity while preserving its post-drag speed. */
public final class ElytraViewForcePolicy {
    private ElytraViewForcePolicy() {
    }

    public static Vec3d alignVelocityWithView(Vec3d velocity, Vec3d lookDirection) {
        double lookLength = lookDirection.length();
        if (lookLength == 0.0) {
            return velocity;
        }

        // Retain the complete post-drag speed, including steering's braking contribution.
        double speed = Math.hypot(Math.hypot(velocity.x, velocity.z), velocity.y);
        return lookDirection.multiply(speed / lookLength);
    }
}
