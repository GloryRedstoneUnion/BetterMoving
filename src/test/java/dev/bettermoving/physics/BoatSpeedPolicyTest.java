package dev.bettermoving.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

final class BoatSpeedPolicyTest {
    @Test
    void forwardSpeedConvergesToMetersPerSecondAcrossSurfaceDrag() {
        for (float decay : new float[] {0.45F, 0.6F, 0.9F, 0.98F, 0.989F}) {
            Vec3d velocity = Vec3d.ZERO;
            for (int tick = 0; tick < 2000; tick++) {
                velocity = BoatSpeedPolicy.accelerate(velocity.multiply(decay),
                        0.0, 0.0, 0.04F, 24.0, decay);
            }
            assertEquals(24.0, velocity.z * 20.0, 1.0E-7);
        }
    }

    @Test
    void reversePaddlingKeepsItsVanillaProportionAndVerticalMotion() {
        Vec3d result = BoatSpeedPolicy.accelerate(new Vec3d(0.0, -0.125, 0.0),
                0.0, 0.0, -0.005F, 24.0, 0.9F);
        assertEquals(-0.125, result.y);
        assertEquals(-0.15 * (1.0 - 0.9F), result.z, 1.0E-9);
    }

    @Test
    void zeroTargetOrZeroInputAddsNoHorizontalMomentum() {
        Vec3d velocity = new Vec3d(0.2, -0.1, -0.3);
        assertEquals(velocity, BoatSpeedPolicy.accelerate(velocity, 0.04F, 0.0, 0.0, 0.0, 0.9F));
        assertEquals(velocity, BoatSpeedPolicy.accelerate(velocity, 0.0, 0.0, 0.0, 24.0, 0.9F));
        assertEquals(velocity, BoatSpeedPolicy.accelerate(velocity, 0.04F, 0.0, 0.0, 24.0, 1.0F));
    }

    @Test
    void maximumDoubleTargetRetainsFiniteVelocity() {
        for (float decay : new float[] {0.45F, 0.6F, 0.9F, 0.989F}) {
            Vec3d velocity = Vec3d.ZERO;
            for (int tick = 0; tick < 2000; tick++) {
                velocity = BoatSpeedPolicy.accelerate(velocity.multiply(decay),
                        0.04F, 0.0, 0.0, Double.MAX_VALUE, decay);
            }
            assertTrue(Double.isFinite(velocity.x));
            assertEquals(1.0, velocity.x / (Double.MAX_VALUE / 20.0), 1.0E-7);
        }
    }
}
