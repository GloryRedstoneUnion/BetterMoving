package dev.bettermoving.compat;

import net.minecraft.entity.vehicle.BoatEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(BoatEntity.class)
public interface BoatMovementProbe {
    @Accessor("velocityDecay")
    void bettermovingTest$setVelocityDecay(float decay);

    @Invoker("updatePaddles")
    void bettermovingTest$updatePaddles();
}
