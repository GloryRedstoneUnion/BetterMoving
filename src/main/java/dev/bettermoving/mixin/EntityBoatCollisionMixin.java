package dev.bettermoving.mixin;

import dev.bettermoving.config.BetterMovingConfigs;
import dev.bettermoving.physics.VirtualPlatform;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityBoatCollisionMixin {
    @Shadow
    private static Vec3d adjustMovementForCollisions(
            Vec3d movement, Box box, List<VoxelShape> collisions) {
        throw new AssertionError();
    }

    @Inject(
            method = "adjustMovementForCollisions(Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;",
            at = @At("HEAD"), cancellable = true)
    private void bettermoving$skipLocalBoatBlockCollisions(
            Vec3d movement, CallbackInfoReturnable<Vec3d> cir) {
        if (!BetterMovingConfigs.BOAT_NOCLIP.getBooleanValue()
                || !((Object) this instanceof BoatEntity boat)) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        World world = boat.getWorld();
        if (client.player == null || !world.isClient || world != client.world
                || boat.getControllingPassenger() != client.player) {
            return;
        }
        // Lithium replaces the block-aware static solver. Use the unchanged shape-only
        // solver at the instance entry point, retaining entity, border and platform collisions.
        Box box = boat.getBoundingBox();
        Box sweep = box.stretch(movement);
        List<VoxelShape> collisions = new ArrayList<>(world.getEntityCollisions(boat, sweep));
        if (world.getWorldBorder().canCollide(boat, sweep)) {
            collisions.add(world.getWorldBorder().asVoxelShape());
        }
        collisions = VirtualPlatform.addMovementCollision(boat, movement, collisions);
        cir.setReturnValue(adjustMovementForCollisions(movement, box, collisions));
    }
}
