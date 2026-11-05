package dev.bettermoving.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

final class BoatPlayerControlPolicyTest {
    @Test
    void strafingUsesForwardPropulsionAndCameraRelativeDirections() {
        Vec3d forward = BoatPlayerControlPolicy.paddleAcceleration(0, false, false, true, false);
        Vec3d left = BoatPlayerControlPolicy.paddleAcceleration(0, true, false, false, false);
        Vec3d right = BoatPlayerControlPolicy.paddleAcceleration(0, false, true, false, false);
        assertEquals(forward.z, left.x);
        assertEquals(-left.x, right.x);
        assertEquals(0, left.z);
        assertEquals(forward.length(),
                BoatPlayerControlPolicy.paddleAcceleration(90, true, false, false, false).z, 1.0E-8);
    }

    @Test
    void diagonalMovementIsNormalizedAndOppositeKeysCancel() {
        assertEquals(0.04F,
                BoatPlayerControlPolicy.paddleAcceleration(37, true, false, true, false).length(), 1.0E-6);
        assertEquals(Vec3d.ZERO,
                BoatPlayerControlPolicy.paddleAcceleration(37, true, true, true, true));
        assertEquals(-0.005F,
                BoatPlayerControlPolicy.paddleAcceleration(0, false, false, false, true).z);
    }

    @Test
    void jumpingUsesPlayerGravityAndDamping() {
        assertEquals((0.42F - 0.08) * 0.98F, BoatPlayerControlPolicy.nextJumpVelocity(0.42F));
        double y = 0;
        double peak = 0;
        double velocity = 0.42F;
        for (int tick = 0; tick < 20; tick++) {
            y += velocity;
            peak = Math.max(peak, y);
            velocity = BoatPlayerControlPolicy.nextJumpVelocity(velocity);
        }
        assertEquals(1.252203340253729, peak, 1.0E-7);
    }
}
