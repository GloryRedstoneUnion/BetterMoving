package dev.bettermoving.mixin;

import dev.bettermoving.physics.VirtualPlatform;
import dev.bettermoving.physics.VoidProtectionPlatform;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public abstract class EntityVirtualPlatformMixin {
    @ModifyVariable(
            method = "adjustMovementForCollisions(Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;",
            at = @At("STORE"), ordinal = 0)
    private List<VoxelShape> bettermoving$addVirtualPlatform(
            List<VoxelShape> collisions, Vec3d movement) {
        // The stored list survives Lithium's redirect of the entity-collision query.
        List<VoxelShape> result = VirtualPlatform.addMovementCollision(
                (Entity) (Object) this, movement, collisions);
        return VoidProtectionPlatform.addMovementCollision((Entity) (Object) this, movement, result);
    }
}
