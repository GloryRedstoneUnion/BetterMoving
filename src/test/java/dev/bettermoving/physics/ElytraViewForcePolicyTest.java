package dev.bettermoving.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

final class ElytraViewForcePolicyTest {
    private static final double TOLERANCE = 1.0E-10;

    @Test
    void turningPreservesTheCalculatedSpeed() {
        Vec3d damped = new Vec3d(0.9, 0.0, 0.1).multiply(0.99F, 0.98F, 0.99F);

        Vec3d result = ElytraViewForcePolicy.alignVelocityWithView(damped, new Vec3d(0, 0, 1));

        assertEquals(damped.length(), result.length(), TOLERANCE,
                "Turning must not convert the steering correction into extra speed");
    }

    @Test
    void alignsTheCompleteVelocityWithTheLookDirectionWithoutChangingItsMagnitude() {
        Vec3d vanillaUndampedVelocity = new Vec3d(0.51, -0.12, 0.28);
        Vec3d lookDirection = new Vec3d(0.0, -0.6, 0.8);
        Vec3d vanillaDampedVelocity = vanillaUndampedVelocity.multiply(0.99F, 0.98F, 0.99F);

        Vec3d result = ElytraViewForcePolicy.alignVelocityWithView(vanillaDampedVelocity, lookDirection);

        assertEquals(vanillaDampedVelocity.length(), result.length(), TOLERANCE);
        assertEquals(0.0, result.crossProduct(lookDirection).length(), TOLERANCE);
        assertTrue(result.dotProduct(lookDirection) > 0.0);
    }

    @Test
    void preservesZeroVelocityAndHandlesAnUndefinedLookDirection() {
        Vec3d damped = new Vec3d(0.396, -0.196, 0.099);

        assertEquals(damped, ElytraViewForcePolicy.alignVelocityWithView(damped, Vec3d.ZERO));
        assertEquals(Vec3d.ZERO, ElytraViewForcePolicy.alignVelocityWithView(Vec3d.ZERO, new Vec3d(1, 0, 0)));
    }

    @Test
    void verticalAndReverseTurnsPreserveSpeed() {
        Vec3d velocity = new Vec3d(3.0, -4.0, 0.0);

        assertEquals(new Vec3d(0, -5, 0),
                ElytraViewForcePolicy.alignVelocityWithView(velocity, new Vec3d(0, -1, 0)));
        assertEquals(new Vec3d(0, 5, 0),
                ElytraViewForcePolicy.alignVelocityWithView(velocity, new Vec3d(0, 1, 0)));
        assertEquals(new Vec3d(-5, 0, 0),
                ElytraViewForcePolicy.alignVelocityWithView(velocity, new Vec3d(-1, 0, 0)));
    }

    @Test
    void repeatedTurnsPreserveSpeedWithoutAccumulation() {
        Random random = new Random(151);
        Vec3d velocity = new Vec3d(3.0, -4.0, 0.0);
        for (int tick = 0; tick < 10000; tick++) {
            Vec3d look = new Vec3d(random.nextDouble() - 0.5,
                    random.nextDouble() - 0.5, random.nextDouble() - 0.5);
            velocity = ElytraViewForcePolicy.alignVelocityWithView(velocity, look);
            assertEquals(5.0, velocity.length(), TOLERANCE, "Speed drift at tick " + tick);
            assertEquals(0.0, velocity.crossProduct(look).length(), TOLERANCE);
            assertTrue(velocity.dotProduct(look) > 0.0);
        }
    }

    @Test
    void supportsLargeFiniteFireworkSpeeds() {
        Vec3d velocity = new Vec3d(Double.MAX_VALUE / 40.0, 0.0, 0.0);
        Vec3d result = ElytraViewForcePolicy.alignVelocityWithView(velocity, new Vec3d(0, -1, 0));

        assertEquals(new Vec3d(0.0, -velocity.x, 0.0), result);
    }
}
