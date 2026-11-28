package dev.bettermoving.physics;

import net.minecraft.util.math.Vec3d;

/** Reorients Elytra's per-tick force while preserving vanilla drag and force magnitude. */
public final class ElytraViewForcePolicy {
    private static final double MINIMUM_FORCE = 1.0E-12;
    private static final double HORIZONTAL_DRAG = 0.99F;
    private static final double VERTICAL_DRAG = 0.98F;

    private ElytraViewForcePolicy() {
    }

    public static Vec3d redirectDampedVelocity(
            Vec3d startingVelocity,
            Vec3d dampedVelocity,
            Vec3d lookDirection) {
        Vec3d undampedVelocity = dampedVelocity.multiply(
                1.0 / HORIZONTAL_DRAG,
                1.0 / VERTICAL_DRAG,
                1.0 / HORIZONTAL_DRAG);
        Vec3d force = undampedVelocity.subtract(startingVelocity);
        double forceLength = force.length();
        if (forceLength <= MINIMUM_FORCE || lookDirection.lengthSquared() == 0.0) {
            return dampedVelocity;
        }

        Vec3d redirectedVelocity = startingVelocity.add(lookDirection.normalize().multiply(forceLength));
        return redirectedVelocity.multiply(HORIZONTAL_DRAG, VERTICAL_DRAG, HORIZONTAL_DRAG);
    }
}
