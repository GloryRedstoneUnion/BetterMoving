package dev.bettermoving.physics;

import dev.bettermoving.config.BetterMovingConfigs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.vehicle.BoatEntity;

public final class BoatCameraSteering {
    private BoatCameraSteering() {
    }

    public static void tick(MinecraftClient client) {
        if (client.player == null
                || !(client.player.getVehicle() instanceof BoatEntity boat)
                || !isActiveFor(boat)) {
            return;
        }

        float yaw = client.player.getYaw();
        boat.setYaw(yaw);
        boat.setBodyYaw(yaw);
        boat.setHeadYaw(yaw);
    }

    public static boolean isActiveFor(BoatEntity boat) {
        MinecraftClient client = MinecraftClient.getInstance();
        return BetterMovingConfigs.BOAT_CAMERA_STEERING.getBooleanValue()
                && client.player != null && client.world != null
                && boat.getWorld() == client.world
                && client.player.getVehicle() == boat
                && boat.getControllingPassenger() == client.player;
    }

    public static boolean usesPlayerControls(BoatEntity boat) {
        return BetterMovingConfigs.BOAT_PLAYER_CONTROLS.getBooleanValue() && isActiveFor(boat);
    }
}
