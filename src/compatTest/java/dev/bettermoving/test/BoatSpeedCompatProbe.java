package dev.bettermoving.test;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.bettermoving.BetterMovingClient;
import dev.bettermoving.compat.BoatMovementProbe;
import dev.bettermoving.config.BetterMovingConfigs;
import fi.dy.masa.malilib.config.ConfigUtils;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.entity.vehicle.ChestBoatEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public final class BoatSpeedCompatProbe {
    private BoatSpeedCompatProbe() {
    }

    public static void verify(MinecraftClient client) {
        JsonObject saved = new JsonObject();
        ConfigUtils.writeConfigBase(saved, "options", BetterMovingConfigs.OPTIONS);
        Vec3d originalPosition = client.player.getPos();
        Vec3d originalVelocity = client.player.getVelocity();
        BlockPos floor = client.player.getBlockPos().withY(256);
        try {
            verifyConfiguration();
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
            BetterMovingConfigs.VOID_PROTECTION_PLATFORM.setBooleanValue(false);
            BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(true);
            BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.setDoubleValue(24.0);
            for (Block surface : new Block[] {Blocks.WATER, Blocks.STONE, Blocks.ICE, Blocks.BLUE_ICE}) {
                prepareSurface(client, floor, surface);
                verifyEquilibrium(client, floor, surface == Blocks.WATER, false, BoatEntity.Type.OAK, false, 1200);
            }
            prepareSurface(client, floor, Blocks.AIR);
            for (BoatEntity.Type type : BoatEntity.Type.values()) {
                verifyEquilibrium(client, floor, false, false, type, true, 180);
                verifyEquilibrium(client, floor, false, true, type, true, 180);
            }
            verifyInputsAndToggle(client, floor);
            verifyIsolationAndLimits(client, floor);
            verifyServerIsolation(client);
            BetterMovingClient.LOGGER.info("Boat speed compatibility checks passed: target equilibrium on water, "
                    + "stone, ice, blue ice and virtual platforms; all boat variants; steering, reverse, coasting, "
                    + "toggles, limits, configuration and client/server isolation");
        } finally {
            client.player.stopRiding();
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
            ConfigUtils.readConfigBase(saved, "options", BetterMovingConfigs.OPTIONS);
            client.player.setPosition(originalPosition);
            client.player.setVelocity(originalVelocity);
        }
    }

    private static void verifyConfiguration() {
        check(!BetterMovingConfigs.SIMULATE_BOAT_SPEED.getDefaultBooleanValue(), "Boat speed must default off");
        check(BetterMovingConfigs.SIMULATE_BOAT_SPEED.getKeybind().getStringValue().isEmpty(),
                "Boat speed must default to an unbound hotkey");
        check(BetterMovingConfigs.ALL_HOTKEYS.contains(BetterMovingConfigs.SIMULATE_BOAT_SPEED),
                "Boat speed toggle is missing from registered hotkeys");
        check(BetterMovingConfigs.GUI_OPTIONS.contains(BetterMovingConfigs.SIMULATE_BOAT_SPEED)
                        && BetterMovingConfigs.GUI_OPTIONS.contains(BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED),
                "Boat speed options are missing from the configuration screen");
        close("Default boat speed", 8.0, BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.getDefaultDoubleValue());
        check(BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.getMaxDoubleValue() == Double.MAX_VALUE,
                "Boat target speed must accept Double.MAX_VALUE");
        BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(true);
        BetterMovingConfigs.SIMULATE_BOAT_SPEED.getKeybind().setValueFromString("LEFT_ALT,B");
        BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.setDoubleValue(27.5);
        JsonObject serialized = new JsonObject();
        ConfigUtils.writeConfigBase(serialized, "options", BetterMovingConfigs.OPTIONS);
        BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(false);
        BetterMovingConfigs.SIMULATE_BOAT_SPEED.getKeybind().setValueFromString("");
        BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.setDoubleValue(8.0);
        ConfigUtils.readConfigBase(serialized, "options", BetterMovingConfigs.OPTIONS);
        check(BetterMovingConfigs.SIMULATE_BOAT_SPEED.getBooleanValue(), "Boat speed toggle did not persist");
        check("LEFT_ALT,B".equals(BetterMovingConfigs.SIMULATE_BOAT_SPEED.getKeybind().getStringValue()),
                "Boat speed hotkey did not persist");
        close("Boat target speed persistence", 27.5, BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.getDoubleValue());
        BetterMovingConfigs.SIMULATE_BOAT_SPEED.getKeybind().setValueFromString("");
    }

    private static void verifyEquilibrium(MinecraftClient client, BlockPos floor, boolean water,
            boolean chest, BoatEntity.Type type, boolean platform, int ticks) {
        double y = floor.getY() - (water ? 0.2 : 0.0);
        client.player.setPosition(floor.getX() + 0.5, y, floor.getZ() + 0.5);
        BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(platform);
        BoatEntity boat = chest
                ? new ChestBoatEntity(client.world, floor.getX() + 0.5, y, floor.getZ() + 0.5)
                : new BoatEntity(client.world, floor.getX() + 0.5, y, floor.getZ() + 0.5);
        boat.setVariant(type);
        check(client.player.startRiding(boat, true), "Could not mount boat speed probe");
        try {
            boat.setYaw(-90.0F);
            boat.setInputs(false, false, true, false);
            for (int tick = 0; tick < ticks; tick++) {
                // Keep the hull over the same test surface while measuring real per-tick displacement.
                boat.setPosition(floor.getX() + 0.5, y, floor.getZ() + 0.5);
                boat.tick();
                boat.updatePassengerPosition(client.player);
                if (platform) {
                    close("Boat fell through the virtual platform with custom speed", y, boat.getY());
                }
            }
            close("Boat target velocity for " + type + " chest=" + chest, 24.0,
                    boat.getVelocity().horizontalLength() * 20.0);
            close("Boat target displacement", 24.0, (boat.getX() - (floor.getX() + 0.5)) * 20.0);
        } finally {
            client.player.stopRiding();
            boat.discard();
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
        }
    }

    private static void verifyInputsAndToggle(MinecraftClient client, BlockPos floor) {
        for (boolean[] input : new boolean[][] {
                {false, false, true, false}, {false, false, false, true},
                {true, false, false, false}, {false, true, true, false}, {false, false, false, false}}) {
            Sample vanilla = sample(client, floor, false, input, Vec3d.ZERO);
            Sample enabled = sample(client, floor, true, input, Vec3d.ZERO);
            close("Forward/reverse/steering speed ratio X", vanilla.velocity.x * 3.0, enabled.velocity.x);
            close("Forward/reverse/steering speed ratio Z", vanilla.velocity.z * 3.0, enabled.velocity.z);
            close("Boat gravity changed", vanilla.velocity.y, enabled.velocity.y);
            close("Boat steering changed", vanilla.yaw, enabled.yaw);
        }
        Vec3d momentum = new Vec3d(0.8, -0.1, -0.6);
        boolean[] noInput = {false, false, false, false};
        Sample vanilla = sample(client, floor, false, noInput, momentum);
        Sample enabled = sample(client, floor, true, noInput, momentum);
        close("Coasting X changed", vanilla.velocity.x, enabled.velocity.x);
        close("Coasting Z changed", vanilla.velocity.z, enabled.velocity.z);
        close("Falling changed", vanilla.velocity.y, enabled.velocity.y);

        BoatEntity boat = new BoatEntity(client.world, floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
        check(client.player.startRiding(boat, true), "Could not mount toggle probe");
        try {
            boat.setNoGravity(true);
            boat.setYaw(0.0F);
            boat.setInputs(false, false, true, false);
            BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(true);
            for (int tick = 0; tick < 180; tick++) {
                boat.tick();
            }
            close("Forward target before toggle", 1.2, boat.getVelocity().z);
            BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(false);
            boat.tick();
            close("Disabling restores vanilla propulsion", 1.2 * 0.9F + 0.04F, boat.getVelocity().z);
            BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(true);
            BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.setDoubleValue(0.0);
            double previousSpeed = boat.getVelocity().z;
            boat.tick();
            close("Zero target still adds propulsion", previousSpeed * 0.9F, boat.getVelocity().z);
            BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.setDoubleValue(24.0);
            boat.setVelocity(Vec3d.ZERO);
            boat.setInputs(false, false, false, true);
            for (int tick = 0; tick < 180; tick++) {
                boat.tick();
            }
            close("Reverse target preserves vanilla proportion", -3.0, boat.getVelocity().z * 20.0);
        } finally {
            client.player.stopRiding();
            boat.discard();
        }
    }

    private static Sample sample(MinecraftClient client, BlockPos floor, boolean enabled,
            boolean[] inputs, Vec3d momentum) {
        BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(enabled);
        BoatEntity boat = new BoatEntity(client.world, floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
        check(client.player.startRiding(boat, true), "Could not mount boat input probe");
        try {
            boat.setInputs(inputs[0], inputs[1], inputs[2], inputs[3]);
            boat.setVelocity(momentum);
            boat.tick();
            return new Sample(boat.getVelocity(), boat.getYaw());
        } finally {
            client.player.stopRiding();
            boat.discard();
        }
    }

    private static void verifyIsolationAndLimits(MinecraftClient client, BlockPos floor) {
        BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(true);
        OtherClientPlayerEntity remote = new OtherClientPlayerEntity(client.world,
                new GameProfile(UUID.randomUUID(), "BoatDriverProbe"));
        BoatEntity boat = new BoatEntity(client.world, floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
        try {
            boat.setInputs(false, false, true, false);
            BoatMovementProbe probe = (BoatMovementProbe) boat;
            probe.bettermovingTest$setVelocityDecay(0.9F);
            probe.bettermovingTest$updatePaddles();
            close("Empty boat was affected", 0.0, boat.getVelocity().z);
            check(remote.startRiding(boat, true), "Could not mount remote boat driver");
            check(client.player.startRiding(boat, true), "Could not mount local second passenger");
            probe.bettermovingTest$updatePaddles();
            close("Remote-driven boat was affected", 0.04F, boat.getVelocity().z);
            client.player.stopRiding();
            remote.stopRiding();
            check(client.player.startRiding(boat, true), "Could not mount maximum target probe");
            boat.setVelocity(Vec3d.ZERO);
            BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.setDoubleValue(Double.MAX_VALUE);
            probe.bettermovingTest$updatePaddles();
            check(Double.isFinite(boat.getVelocity().z) && boat.getVelocity().z > 1.0E300,
                    "Maximum boat speed overflowed or was clamped below the type maximum");
        } finally {
            client.player.stopRiding();
            remote.stopRiding();
            boat.discard();
            BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.setDoubleValue(24.0);
        }
    }

    private static void verifyServerIsolation(MinecraftClient client) {
        client.getServer().submit(() -> {
            BoatEntity boat = new BoatEntity(client.getServer().getOverworld(), 0.0, 256.0, 0.0);
            ArmorStandEntity passenger = new ArmorStandEntity(client.getServer().getOverworld(), 0.0, 256.0, 0.0);
            try {
                check(passenger.startRiding(boat, true), "Could not mount server passenger");
                boat.setInputs(false, false, true, false);
                ((BoatMovementProbe) boat).bettermovingTest$setVelocityDecay(0.9F);
                ((BoatMovementProbe) boat).bettermovingTest$updatePaddles();
                close("Server boat propulsion changed", 0.04F, boat.getVelocity().z);
            } finally {
                passenger.stopRiding();
                boat.discard();
                passenger.discard();
            }
        }).join();
    }

    private static void prepareSurface(MinecraftClient client, BlockPos floor, Block surface) {
        for (BlockPos pos : BlockPos.iterate(floor.add(-3, -2, -3), floor.add(3, 3, 3))) {
            client.world.setBlockState(pos, (pos.getY() == floor.getY() - 1 ? surface : Blocks.AIR)
                    .getDefaultState(), Block.NOTIFY_LISTENERS);
        }
    }

    private static void close(String label, double expected, double actual) {
        check(Math.abs(expected - actual) < 1.0E-4, label + ": expected " + expected + " but got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private record Sample(Vec3d velocity, float yaw) {
    }
}
