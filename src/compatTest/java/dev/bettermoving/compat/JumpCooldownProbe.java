package dev.bettermoving.compat;

import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface JumpCooldownProbe {
    @Accessor("jumpingCooldown")
    int bettermovingTest$getJumpCooldown();

    @Accessor("jumpingCooldown")
    void bettermovingTest$setJumpCooldown(int ticks);
}
