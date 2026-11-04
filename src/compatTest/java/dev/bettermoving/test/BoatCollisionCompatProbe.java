package dev.bettermoving.test;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.bettermoving.BetterMovingClient;
import dev.bettermoving.config.BetterMovingConfigs;
import dev.bettermoving.physics.BoatCameraSteering;
import fi.dy.masa.malilib.config.ConfigUtils;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.entity.vehicle.ChestBoatEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public final class BoatCollisionCompatProbe {
    private BoatCollisionCompatProbe() {
    }

    public static void verify(MinecraftClient client) {
        JsonObject saved = new JsonObject();
        ConfigUtils.writeConfigBase(saved, "options", BetterMovingConfigs.OPTIONS);
        Vec3d originalPosition = client.player.getPos();
        Vec3d originalVelocity = client.player.getVelocity();
        BlockPos origin = client.player.getBlockPos().withY(256);
        try {
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
            BetterMovingConfigs.VOID_PROTECTION_PLATFORM.setBooleanValue(false);
            BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(false);
            verifyConfiguration();
            verifyCameraSteering(client, origin);
            prepareObstacles(client, origin);
            for (BoatEntity.Type type : BoatEntity.Type.values()) {
                for (boolean chest : new boolean[] {false, true}) {
                    verifyCollisions(client, origin, type, chest);
                }
            }
            verifyEntityAndBorderCollisions(client, origin);
            verifyPaddlingAndFalling(client, origin);
            verifyIsolation(client, origin);
            verifyServerIsolation(client, origin);
            BetterMovingClient.LOGGER.info("Boat camera steering and noclip compatibility checks passed: camera-following yaw, "
                    + "live view changes, disabled behavior, local-driver activation, configuration; all boat and chest boat "
                    + "variants; thick walls, floors and ceilings; virtual platform landing and sliding; "
                    + "entity and world border collisions; paddling, custom boat speed, natural falling, toggles, configuration, remote drivers, "
                    + "local passengers, empty boats, players and server isolation");
        } finally {
            client.player.stopRiding();
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
            ConfigUtils.readConfigBase(saved, "options", BetterMovingConfigs.OPTIONS);
            client.player.setPosition(originalPosition);
            client.player.setVelocity(originalVelocity);
        }
    }

    private static void verifyConfiguration() {
        check(!BetterMovingConfigs.BOAT_CAMERA_STEERING.getDefaultBooleanValue(),
                "Boat camera steering must default off");
        check(BetterMovingConfigs.BOAT_CAMERA_STEERING.getKeybind().getStringValue().isEmpty(),
                "Boat camera steering must default to an unbound hotkey");
        check(BetterMovingConfigs.GUI_OPTIONS.contains(BetterMovingConfigs.BOAT_CAMERA_STEERING)
                        && BetterMovingConfigs.ALL_HOTKEYS.contains(BetterMovingConfigs.BOAT_CAMERA_STEERING),
                "Boat camera steering is missing from the GUI or registered hotkeys");
        BetterMovingConfigs.BOAT_CAMERA_STEERING.setBooleanValue(true);
        BetterMovingConfigs.BOAT_CAMERA_STEERING.getKeybind().setValueFromString("LEFT_ALT,B");
        JsonObject cameraSteeringSerialized = new JsonObject();
        ConfigUtils.writeConfigBase(cameraSteeringSerialized, "options", BetterMovingConfigs.OPTIONS);
        BetterMovingConfigs.BOAT_CAMERA_STEERING.setBooleanValue(false);
        BetterMovingConfigs.BOAT_CAMERA_STEERING.getKeybind().setValueFromString("");
        ConfigUtils.readConfigBase(cameraSteeringSerialized, "options", BetterMovingConfigs.OPTIONS);
        check(BetterMovingConfigs.BOAT_CAMERA_STEERING.getBooleanValue(),
                "Boat camera steering toggle did not persist");
        check("LEFT_ALT,B".equals(BetterMovingConfigs.BOAT_CAMERA_STEERING.getKeybind().getStringValue()),
                "Boat camera steering hotkey did not persist");
        BetterMovingConfigs.BOAT_CAMERA_STEERING.getKeybind().setValueFromString("");

        check(!BetterMovingConfigs.BOAT_NOCLIP.getDefaultBooleanValue(), "Boat noclip must default off");
        check(BetterMovingConfigs.BOAT_NOCLIP.getKeybind().getStringValue().isEmpty(),
                "Boat noclip must default to an unbound hotkey");
        check(BetterMovingConfigs.GUI_OPTIONS.contains(BetterMovingConfigs.BOAT_NOCLIP)
                        && BetterMovingConfigs.ALL_HOTKEYS.contains(BetterMovingConfigs.BOAT_NOCLIP),
                "Boat noclip is missing from the GUI or registered hotkeys");
        BetterMovingConfigs.BOAT_NOCLIP.setBooleanValue(true);
        BetterMovingConfigs.BOAT_NOCLIP.getKeybind().setValueFromString("LEFT_ALT,N");
        JsonObject serialized = new JsonObject();
        ConfigUtils.writeConfigBase(serialized, "options", BetterMovingConfigs.OPTIONS);
        BetterMovingConfigs.BOAT_NOCLIP.setBooleanValue(false);
        BetterMovingConfigs.BOAT_NOCLIP.getKeybind().setValueFromString("");
        ConfigUtils.readConfigBase(serialized, "options", BetterMovingConfigs.OPTIONS);
        check(BetterMovingConfigs.BOAT_NOCLIP.getBooleanValue(), "Boat noclip toggle did not persist");
        check("LEFT_ALT,N".equals(BetterMovingConfigs.BOAT_NOCLIP.getKeybind().getStringValue()),
                "Boat noclip hotkey did not persist");
        BetterMovingConfigs.BOAT_NOCLIP.getKeybind().setValueFromString("");
    }

    private static void verifyCameraSteering(MinecraftClient client, BlockPos origin) {
        Vec3d start = new Vec3d(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        BoatEntity boat = new BoatEntity(client.world, start.x, start.y, start.z);
        float originalYaw = client.player.getYaw();
        try {
            check(client.player.startRiding(boat, true), "Could not mount camera steering probe");
            BetterMovingConfigs.BOAT_CAMERA_STEERING.setBooleanValue(true);
            client.player.setYaw(37.0F);
            boat.setYaw(-90.0F);
            BoatCameraSteering.tick(client);
            close("Boat camera steering did not follow the player's view", 37.0, boat.getYaw());

            client.player.setYaw(-123.0F);
            BoatCameraSteering.tick(client);
            close("Boat camera steering did not update with the player's view", -123.0, boat.getYaw());

            BetterMovingConfigs.BOAT_CAMERA_STEERING.setBooleanValue(false);
            boat.setYaw(11.0F);
            client.player.setYaw(75.0F);
            BoatCameraSteering.tick(client);
            close("Disabled boat camera steering changed the boat yaw", 11.0, boat.getYaw());
        } finally {
            BetterMovingConfigs.BOAT_CAMERA_STEERING.setBooleanValue(false);
            client.player.stopRiding();
            boat.discard();
            client.player.setYaw(originalYaw);
        }
    }

    private static void verifyCollisions(MinecraftClient client, BlockPos origin,
            BoatEntity.Type type, boolean chest) {
        Vec3d start = new Vec3d(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        BoatEntity boat = chest ? new ChestBoatEntity(client.world, start.x, start.y, start.z)
                : new BoatEntity(client.world, start.x, start.y, start.z);
        boat.setVariant(type);
        check(client.player.startRiding(boat, true), "Could not mount boat collision probe");
        try {
            BetterMovingConfigs.BOAT_NOCLIP.setBooleanValue(false);
            boat.move(MovementType.SELF, new Vec3d(6.0, 0.0, 0.0));
            check(boat.getX() < start.x + 2.0 && boat.horizontalCollision,
                    "Disabled boat noclip did not preserve the wall collision");
            boat.setPosition(start);
            boat.move(MovementType.SELF, new Vec3d(0.0, -3.0, 0.0));
            close("Disabled noclip must retain ground collision", start.y, boat.getY());

            BetterMovingConfigs.BOAT_NOCLIP.setBooleanValue(true);
            for (Vec3d movement : new Vec3d[] {
                    new Vec3d(6.0, 0.0, 0.0), new Vec3d(-6.0, 0.0, 0.0),
                    new Vec3d(0.0, 0.0, 6.0), new Vec3d(0.0, 0.0, -6.0),
                    new Vec3d(6.0, -3.0, 6.0), new Vec3d(3.0, -3.0, 6.0),
                    new Vec3d(6.0, -3.0, 3.0), new Vec3d(0.0, 6.0, 0.0)}) {
                boat.setPosition(start);
                boat.move(MovementType.SELF, movement);
                vectorClose("Noclip through real blocks for " + type + " chest=" + chest,
                        start.add(movement), boat.getPos());
                check(!boat.horizontalCollision && !boat.verticalCollision && !boat.noClip,
                        "Real collisions or the entity-wide noClip flag leaked into movement");
            }

            boat.setPosition(start);
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(true);
            boat.setPosition(start.add(0.0, 5.0, 0.0));
            boat.move(MovementType.SELF, new Vec3d(6.0, -10.0, 6.0));
            vectorClose("Virtual platform must catch a noclip boat", start.add(6.0, 0.0, 6.0), boat.getPos());
            check(boat.isOnGround() && boat.verticalCollision && !boat.horizontalCollision,
                    "Virtual platform lost ordinary ground collision");
            boat.move(MovementType.SELF, new Vec3d(-12.0, -1.0, -12.0));
            vectorClose("Noclip boat must slide on the platform through walls",
                    start.add(-6.0, 0.0, -6.0), boat.getPos());
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
            boat.move(MovementType.SELF, new Vec3d(0.0, -3.0, 0.0));
            close("Disabling the platform must allow falling", start.y - 3.0, boat.getY());

            BetterMovingConfigs.BOAT_NOCLIP.setBooleanValue(false);
            boat.setPosition(start);
            boat.move(MovementType.SELF, new Vec3d(6.0, 0.0, 0.0));
            check(boat.horizontalCollision && boat.getX() < start.x + 2.0,
                    "Disabling boat noclip did not restore wall collision");
            check(client.world.getBlockState(origin.add(2, 0, 0)).isOf(Blocks.STONE),
                    "Boat noclip changed a real block");
            check(client.world.getBlockCollisions(boat,
                    boat.getBoundingBox().stretch(6.0, 0.0, 0.0)).iterator().hasNext(),
                    "Boat noclip changed general world collision queries");
        } finally {
            client.player.stopRiding();
            boat.discard();
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
        }
    }

    private static void verifyEntityAndBorderCollisions(MinecraftClient client, BlockPos origin) {
        Vec3d start = new Vec3d(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        BoatEntity boat = new BoatEntity(client.world, start.x, start.y, start.z);
        BoatEntity obstacle = new BoatEntity(client.world, start.x + 3.0, start.y, start.z);
        BetterMovingConfigs.BOAT_NOCLIP.setBooleanValue(true);
        BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
        check(client.player.startRiding(boat, true), "Could not mount entity collision probe");
        client.world.addEntity(obstacle.getId(), obstacle);
        var border = client.world.getWorldBorder();
        double centerX = border.getCenterX();
        double centerZ = border.getCenterZ();
        double size = border.getSize();
        try {
            check(!client.world.getEntityCollisions(boat,
                    boat.getBoundingBox().stretch(6.0, 0.0, 0.0)).isEmpty(),
                    "Entity collision probe has no obstacle shape");
            boat.move(MovementType.SELF, new Vec3d(6.0, 0.0, 0.0));
            close("Noclip must retain other boat collision",
                    obstacle.getBoundingBox().minX - boat.getWidth() / 2.0, boat.getX());
            check(boat.horizontalCollision, "Noclip lost entity collision flags");
            client.world.removeEntity(obstacle.getId(), net.minecraft.entity.Entity.RemovalReason.DISCARDED);

            border.setCenter(start.x, start.z);
            border.setSize(8.0);
            boat.setPosition(start);
            boat.move(MovementType.SELF, new Vec3d(6.0, 0.0, 0.0));
            close("Noclip must retain world border collision",
                    Math.ceil(border.getBoundEast()) - boat.getWidth() / 2.0, boat.getX());
            check(boat.horizontalCollision, "Noclip lost world border collision flags");
        } finally {
            border.setCenter(centerX, centerZ);
            border.setSize(size);
            client.world.removeEntity(obstacle.getId(), net.minecraft.entity.Entity.RemovalReason.DISCARDED);
            client.player.stopRiding();
            boat.discard();
        }
    }

    private static void verifyPaddlingAndFalling(MinecraftClient client, BlockPos origin) {
        Vec3d start = new Vec3d(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        BetterMovingConfigs.BOAT_NOCLIP.setBooleanValue(true);
        for (boolean customSpeed : new boolean[] {false, true}) {
            BoatEntity boat = new BoatEntity(client.world, start.x, start.y, start.z);
            check(client.player.startRiding(boat, true), "Could not mount paddling probe");
            try {
                BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(customSpeed);
                BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.setDoubleValue(24.0);
                BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(true);
                boat.setYaw(-90.0F);
                boat.setInputs(false, false, true, false);
                for (int tick = 0; tick < 70; tick++) {
                    boat.tick();
                    boat.updatePassengerPosition(client.player);
                    close("Paddling boat fell through its virtual platform", start.y, boat.getY());
                    check(!boat.horizontalCollision, "Paddling boat hit a real wall");
                }
                check(boat.getX() > start.x + 6.0, "Paddling boat did not pass through the wall");
                BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
                boat.setPosition(start);
                boat.setVelocity(Vec3d.ZERO);
                boat.setInputs(false, false, false, false);
                for (int tick = 0; tick < 15; tick++) {
                    boat.tick();
                }
                check(boat.getY() < start.y - 1.0, "Noclip boat did not fall through the real floor");
                boat.setPosition(start);
                boat.setVelocity(Vec3d.ZERO);
                BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(true);
                boat.setPosition(start.add(0.0, 3.0, 0.0));
                for (int tick = 0; tick < 40; tick++) {
                    boat.tick();
                    check(boat.getY() >= start.y - 1.0E-6, "Naturally falling boat crossed the platform");
                }
                close("Naturally falling boat must land on the platform", start.y, boat.getY());
            } finally {
                BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
                client.player.stopRiding();
                boat.discard();
            }
        }
        BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(false);
    }

    private static void verifyIsolation(MinecraftClient client, BlockPos origin) {
        BetterMovingConfigs.BOAT_NOCLIP.setBooleanValue(true);
        Vec3d start = new Vec3d(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        BoatEntity boat = new BoatEntity(client.world, start.x, start.y, start.z);
        OtherClientPlayerEntity remote = new OtherClientPlayerEntity(client.world,
                new GameProfile(UUID.randomUUID(), "NoclipDriverProbe"));
        try {
            boat.move(MovementType.SELF, new Vec3d(6.0, 0.0, 0.0));
            check(boat.horizontalCollision && boat.getX() < start.x + 2.0, "Empty boat ignored walls");
            boat.setPosition(start);
            check(remote.startRiding(boat, true), "Could not mount remote driver");
            check(client.player.startRiding(boat, true), "Could not mount local second passenger");
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(true);
            boat.move(MovementType.SELF, new Vec3d(6.0, 0.0, 0.0));
            check(boat.horizontalCollision && boat.getX() < start.x + 2.0,
                    "Local passenger made a remote driver's boat ignore walls");
            client.player.stopRiding();
            remote.stopRiding();
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
            check(client.player.startRiding(boat, true), "Could not switch to local driver");
            boat.setPosition(start);
            boat.move(MovementType.SELF, new Vec3d(6.0, 0.0, 0.0));
            close("Local driver did not activate noclip immediately", start.x + 6.0, boat.getX());
            client.player.stopRiding();
            boat.setPosition(start);
            boat.move(MovementType.SELF, new Vec3d(6.0, 0.0, 0.0));
            check(boat.horizontalCollision, "Dismounting left the boat with noclip");
            client.player.setPosition(start);
            client.player.move(MovementType.SELF, new Vec3d(6.0, 0.0, 0.0));
            check(client.player.horizontalCollision && client.player.getX() < start.x + 2.0,
                    "Boat noclip affected the player on foot");
            ArmorStandEntity other = new ArmorStandEntity(client.world, start.x, start.y, start.z);
            other.move(MovementType.SELF, new Vec3d(6.0, 0.0, 0.0));
            check(other.horizontalCollision, "Boat noclip affected an unrelated entity");
            other.discard();
        } finally {
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
            client.player.stopRiding();
            remote.stopRiding();
            boat.discard();
        }
    }

    private static void verifyServerIsolation(MinecraftClient client, BlockPos origin) {
        client.getServer().submit(() -> {
            var world = client.getServer().getOverworld();
            Vec3d start = new Vec3d(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            BlockPos wall = origin.add(2, 0, 0);
            var previous = world.getBlockState(wall);
            BoatEntity boat = new BoatEntity(world, start.x, start.y, start.z);
            ArmorStandEntity passenger = new ArmorStandEntity(world, start.x, start.y, start.z);
            try {
                world.setBlockState(wall, Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
                check(passenger.startRiding(boat, true), "Could not mount server passenger");
                boat.move(MovementType.SELF, new Vec3d(6.0, 0.0, 0.0));
                check(boat.horizontalCollision && boat.getX() < start.x + 2.0,
                        "Server boat ignored a real block");
            } finally {
                passenger.stopRiding();
                passenger.discard();
                boat.discard();
                world.setBlockState(wall, previous, Block.NOTIFY_LISTENERS);
            }
        }).join();
    }

    private static void prepareObstacles(MinecraftClient client, BlockPos origin) {
        for (BlockPos pos : BlockPos.iterate(origin.add(-8, -4, -8), origin.add(8, 6, 8))) {
            int x = pos.getX() - origin.getX();
            int y = pos.getY() - origin.getY();
            int z = pos.getZ() - origin.getZ();
            boolean solid = y == -1 || y == 3
                    || Math.abs(x) >= 2 && Math.abs(x) <= 4
                    || Math.abs(z) >= 2 && Math.abs(z) <= 4;
            client.world.setBlockState(pos, (solid ? Blocks.STONE : Blocks.AIR).getDefaultState(),
                    Block.NOTIFY_LISTENERS);
        }
    }

    private static void vectorClose(String label, Vec3d expected, Vec3d actual) {
        close(label + " X", expected.x, actual.x);
        close(label + " Y", expected.y, actual.y);
        close(label + " Z", expected.z, actual.z);
    }

    private static void close(String label, double expected, double actual) {
        check(Math.abs(expected - actual) < 1.0E-6, label + ": expected " + expected + " but got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
