package dev.bettermoving.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.bettermoving.config.BetterMovingConfigs;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
public abstract class EntityBoatCollisionMixin {
    @WrapOperation(
            method = "adjustMovementForCollisions(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Box;Lnet/minecraft/world/World;Ljava/util/List;)Lnet/minecraft/util/math/Vec3d;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getBlockCollisions(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Box;)Ljava/lang/Iterable;"))
    private static Iterable<VoxelShape> bettermoving$skipLocalBoatBlockCollisions(
            World world, Entity entity, Box box, Operation<Iterable<VoxelShape>> original) {
        if (BetterMovingConfigs.BOAT_NOCLIP.getBooleanValue() && entity instanceof BoatEntity boat) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null && world.isClient && world == client.world
                    && boat.getControllingPassenger() == client.player) {
                // Virtual platform shapes are supplied separately, alongside entity collisions.
                // Keep the ordinary movement solver so the hull still lands on that platform.
                return List.of();
            }
        }
        return original.call(world, entity, box);
    }
}
