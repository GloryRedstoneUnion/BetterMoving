package dev.bettermoving.physics;

import net.minecraft.util.math.Vec3d;

public final class BoatSpeedPolicy {
    private BoatSpeedPolicy() {
    }

    public static Vec3d accelerate(
            Vec3d velocity, double x, double y, double z,
            double targetSpeedMetersPerSecond, float velocityDecay) {
        // For v' = decay * v + acceleration, the equilibrium is acceleration / (1 - decay).
        double acceleration = (targetSpeedMetersPerSecond / 20.0) * (1.0 - velocityDecay);
        return velocity.add(
                (x / 0.04F) * acceleration,
                y,
                (z / 0.04F) * acceleration);
    }
}
