package dev.bettermoving.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.bettermoving.config.BetterMovingConfigs;
import dev.bettermoving.physics.ElytraViewForcePolicy;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LivingEntity.class, priority = 2100)
public abstract class LivingEntityElytraViewForceMixin {
    @ModifyExpressionValue(
            method = "travel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/math/Vec3d;multiply(DDD)Lnet/minecraft/util/math/Vec3d;",
                    ordinal = 2))
    private Vec3d bettermoving$alignElytraVelocityWithView(Vec3d dampedVelocity) {
        if (!BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.getBooleanValue()
                || !((Object) this instanceof ClientPlayerEntity player)) {
            return dampedVelocity;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (player != client.player
                || player.getWorld() != client.world
                || !player.isFallFlying()) {
            return dampedVelocity;
        }

        return ElytraViewForcePolicy.alignVelocityWithView(dampedVelocity, player.getRotationVector());
    }
}
