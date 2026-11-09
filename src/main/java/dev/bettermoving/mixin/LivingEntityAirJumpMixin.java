package dev.bettermoving.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.bettermoving.config.BetterMovingConfigs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntity.class, priority = 2100)
public abstract class LivingEntityAirJumpMixin {
    @Shadow
    private int jumpingCooldown;

    @Inject(method = "tickMovement", at = {@At("HEAD"), @At("RETURN")})
    private void bettermoving$clearJumpCooldown(CallbackInfo ci) {
        if (this.bettermoving$canAirJump()) {
            this.jumpingCooldown = 0;
        }
    }

    @ModifyExpressionValue(
            method = "tickMovement",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/LivingEntity;isOnGround()Z",
                    ordinal = 2))
    private boolean bettermoving$allowAirJump(boolean onGround) {
        // Only the dry jump branch sees this value; real ground and fluid checks stay intact.
        return onGround || this.bettermoving$canAirJump();
    }

    @Unique
    private boolean bettermoving$canAirJump() {
        return BetterMovingConfigs.CONTINUOUS_AIR_JUMPING.getBooleanValue()
                && (Object) this instanceof ClientPlayerEntity player
                && MinecraftClient.getInstance().player == player
                && player.isAlive()
                && !player.isSpectator()
                && !player.hasVehicle()
                && !player.getAbilities().flying
                && !player.isFallFlying()
                && !player.isUsingRiptide();
    }
}
