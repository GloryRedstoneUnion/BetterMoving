package dev.bettermoving.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.bettermoving.physics.BoatCameraSteering;
import dev.bettermoving.physics.BoatPlayerControlPolicy;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BoatEntity.class)
public abstract class BoatEntityJumpMixin {
    @Shadow private BoatEntity.Location location;

    @Unique private boolean bettermoving$jumping;
    @Unique private double bettermoving$jumpVelocity;
    @Unique private int bettermoving$jumpCooldown;

    @Inject(method = "tick", at = @At("HEAD"))
    private void bettermoving$resetInactiveJump(CallbackInfo ci) {
        // Remote boats skip updateVelocity, so clear state before the logical-side branch too.
        if (!BoatCameraSteering.usesPlayerControls((BoatEntity) (Object) this)) {
            this.bettermoving$jumping = false;
            this.bettermoving$jumpCooldown = 0;
        }
    }

    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/vehicle/BoatEntity;updateVelocity()V"))
    private void bettermoving$updateJump(BoatEntity boat, Operation<Void> original) {
        if (!BoatCameraSteering.usesPlayerControls(boat)) {
            original.call(boat);
            return;
        }

        if (this.bettermoving$jumpCooldown > 0) {
            this.bettermoving$jumpCooldown--;
        }
        boolean landedInWater = this.bettermoving$jumping && this.bettermoving$jumpVelocity <= 0.0
                && this.location != BoatEntity.Location.IN_AIR
                && this.location != BoatEntity.Location.ON_LAND;
        if (landedInWater) {
            this.bettermoving$jumping = false;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (!this.bettermoving$jumping && !landedInWater && this.bettermoving$jumpCooldown == 0
                && client.player.input.jumping
                && (boat.isOnGround() || this.location == BoatEntity.Location.IN_WATER)) {
            this.bettermoving$jumping = true;
            this.bettermoving$jumpVelocity =
                    ((LivingEntityJumpVelocityAccessor) client.player).bettermoving$getJumpVelocity();
            this.bettermoving$jumpCooldown = 10;
        }

        double y = boat.getY();
        original.call(boat);
        if (this.bettermoving$jumping) {
            // Keep vanilla horizontal drag, but exclude water-entry snapping and buoyancy from the jump arc.
            if (boat.getY() != y) {
                boat.setPosition(boat.getX(), y, boat.getZ());
            }
            Vec3d velocity = boat.getVelocity();
            // LivingEntity clears tiny vertical velocities before applying player gravity.
            double jumpVelocity = Math.abs(this.bettermoving$jumpVelocity) < 0.003
                    ? 0.0 : this.bettermoving$jumpVelocity;
            boat.setVelocity(velocity.x, jumpVelocity, velocity.z);
        }
    }

    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/vehicle/BoatEntity;move(Lnet/minecraft/entity/MovementType;Lnet/minecraft/util/math/Vec3d;)V"))
    private void bettermoving$finishJumpTick(
            BoatEntity boat, MovementType type, Vec3d movement, Operation<Void> original) {
        original.call(boat, type, movement);
        if (this.bettermoving$jumping) {
            if (boat.isOnGround()) {
                this.bettermoving$jumping = false;
            } else {
                // Read back collision-clipped velocity so ceilings stop upward movement normally.
                this.bettermoving$jumpVelocity =
                        BoatPlayerControlPolicy.nextJumpVelocity(boat.getVelocity().y);
                Vec3d velocity = boat.getVelocity();
                boat.setVelocity(velocity.x, this.bettermoving$jumpVelocity, velocity.z);
            }
        }
    }
}
