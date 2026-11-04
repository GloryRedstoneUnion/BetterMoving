package dev.bettermoving.physics;

import dev.bettermoving.config.BetterMovingConfigs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.vehicle.BoatEntity;

public final class BoatCameraSteering {
    private BoatCameraSteering() {
    }

    public static void tick(MinecraftClient client) {
        if (!BetterMovingConfigs.BOAT_CAMERA_STEERING.getBooleanValue()
                || client.player == null
                || client.world == null
                || !(client.player.getVehicle() instanceof BoatEntity boat)
                || boat.getWorld() != client.world
                || boat.getControllingPassenger() != client.player) {
            return;
        }

        float yaw = client.player.getYaw();
        boat.setYaw(yaw);
        boat.setBodyYaw(yaw);
        boat.setHeadYaw(yaw);
    }
}
