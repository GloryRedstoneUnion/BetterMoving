package dev.bettermoving.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

final class ElytraViewForcePolicyTest {
    private static final double TOLERANCE = 1.0E-10;

    @Test
    void redirectsTheVanillaForceAlongTheLookDirectionWithoutChangingItsMagnitude() {
        Vec3d startingVelocity = new Vec3d(0.6, -0.05, 0.2);
        Vec3d vanillaUndampedVelocity = new Vec3d(0.51, -0.12, 0.28);
        Vec3d lookDirection = new Vec3d(0.0, -0.6, 0.8);
        Vec3d vanillaDampedVelocity = vanillaUndampedVelocity.multiply(0.99F, 0.98F, 0.99F);

        Vec3d result = ElytraViewForcePolicy.redirectDampedVelocity(
                startingVelocity, vanillaDampedVelocity, lookDirection);
        Vec3d resultForce = result.multiply(1.0 / 0.99F, 1.0 / 0.98F, 1.0 / 0.99F)
                .subtract(startingVelocity);

        assertEquals(vanillaUndampedVelocity.subtract(startingVelocity).length(), resultForce.length(), TOLERANCE);
        assertEquals(0.0, resultForce.crossProduct(lookDirection).length(), TOLERANCE);
        assertTrue(resultForce.dotProduct(lookDirection) > 0.0);
    }

    @Test
    void preservesTheVanillaVelocityWhenTheForceOrLookDirectionIsZero() {
        Vec3d start = new Vec3d(0.4, -0.2, 0.1);
        Vec3d damped = new Vec3d(0.396, -0.196, 0.099);

        assertEquals(damped, ElytraViewForcePolicy.redirectDampedVelocity(start, damped, Vec3d.ZERO));
        Vec3d zeroForce = start.multiply(0.99F, 0.98F, 0.99F);
        assertEquals(zeroForce, ElytraViewForcePolicy.redirectDampedVelocity(start, zeroForce, new Vec3d(1, 0, 0)));
    }
}
