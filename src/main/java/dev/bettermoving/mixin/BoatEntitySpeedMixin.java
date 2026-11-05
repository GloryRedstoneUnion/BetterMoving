package dev.bettermoving.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.bettermoving.config.BetterMovingConfigs;
import dev.bettermoving.physics.BoatCameraSteering;
import dev.bettermoving.physics.BoatPlayerControlPolicy;
import dev.bettermoving.physics.BoatSpeedPolicy;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BoatEntity.class)
public abstract class BoatEntitySpeedMixin {
    @Shadow private float velocityDecay;
    @Shadow private BoatEntity.Location location;
    @Shadow private BoatEntity.Location lastLocation;
    @Shadow private float yawVelocity;
    @Shadow private boolean pressingLeft;
    @Shadow private boolean pressingRight;
    @Shadow private boolean pressingForward;
    @Shadow private boolean pressingBack;

    @WrapOperation(
            method = "updatePaddles",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/vehicle/BoatEntity;setYaw(F)V"))
    private void bettermoving$keepCameraYaw(BoatEntity boat, float yaw, Operation<Void> original) {
        if (BoatCameraSteering.usesPlayerControls(boat)) {
            this.yawVelocity = 0.0F;
            yaw = MinecraftClient.getInstance().player.getYaw();
        }
        original.call(boat, yaw);
    }

    @WrapOperation(
            method = "updatePaddles",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/Vec3d;add(DDD)Lnet/minecraft/util/math/Vec3d;"))
    private Vec3d bettermoving$applyBoatTargetSpeed(
            Vec3d velocity, double x, double y, double z, Operation<Vec3d> original) {
        BoatEntity boat = (BoatEntity) (Object) this;
        MinecraftClient client = MinecraftClient.getInstance();
        if (BoatCameraSteering.usesPlayerControls(boat)) {
            Vec3d acceleration = BoatPlayerControlPolicy.paddleAcceleration(boat.getYaw(),
                    this.pressingLeft, this.pressingRight, this.pressingForward, this.pressingBack);
            x = acceleration.x;
            z = acceleration.z;
        }
        if (!BetterMovingConfigs.SIMULATE_BOAT_SPEED.getBooleanValue()
                || client.player == null || boat.getWorld() != client.world
                || boat.getControllingPassenger() != client.player) {
            return original.call(velocity, x, y, z);
        }

        // Water entry snaps the hull to the surface without applying horizontal decay this tick.
        float decay = this.lastLocation == BoatEntity.Location.IN_AIR
                        && this.location != BoatEntity.Location.IN_AIR
                        && this.location != BoatEntity.Location.ON_LAND
                ? 1.0F : this.velocityDecay;
        Vec3d acceleration = BoatSpeedPolicy.accelerate(Vec3d.ZERO, x, y, z,
                BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.getDoubleValue(), decay);
        return original.call(velocity, acceleration.x, acceleration.y, acceleration.z);
    }
}
