package dev.bettermoving.test;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.bettermoving.BetterMovingClient;
import dev.bettermoving.compat.BoatMovementProbe;
import dev.bettermoving.config.BetterMovingConfigs;
import dev.bettermoving.mixin.LivingEntityJumpVelocityAccessor;
import fi.dy.masa.malilib.config.ConfigUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.entity.vehicle.ChestBoatEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public final class BoatPlayerControlsCompatProbe {
    private BoatPlayerControlsCompatProbe() {
    }

    public static void verify(MinecraftClient client) {
        JsonObject saved = new JsonObject();
        ConfigUtils.writeConfigBase(saved, "options", BetterMovingConfigs.OPTIONS);
        Vec3d position = client.player.getPos();
        Vec3d velocity = client.player.getVelocity();
        float yaw = client.player.getYaw();
        Input input = client.player.input;
        boolean flying = client.player.getAbilities().flying;
        boolean grounded = client.player.isOnGround();
        List<StatusEffectInstance> effects = client.player.getStatusEffects().stream()
                .map(StatusEffectInstance::new).toList();
        BlockPos floor = client.player.getBlockPos().withY(256);
        try {
            verifyConfiguration();
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
            BetterMovingConfigs.VOID_PROTECTION_PLATFORM.setBooleanValue(false);
            BetterMovingConfigs.BOAT_NOCLIP.setBooleanValue(false);
            BetterMovingConfigs.IGNORE_FLUID_PHYSICS.setBooleanValue(false);
            BetterMovingConfigs.SIMULATE_POTION_EFFECTS.setBooleanValue(false);
            BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(false);
            BetterMovingConfigs.BOAT_CAMERA_STEERING.setBooleanValue(true);
            BetterMovingConfigs.BOAT_PLAYER_CONTROLS.setBooleanValue(true);
            client.player.clearStatusEffects();
            client.player.input = new Input();
            client.player.getAbilities().flying = false;
            prepareSurface(client, floor, Blocks.STONE);
            verifyInputs(client, floor);
            verifyEquilibrium(client, floor);
            verifyJumps(client, floor);
            verifyIsolation(client, floor);
            verifyServerIsolation(client);
            BetterMovingClient.LOGGER.info("Boat player controls compatibility checks passed: A/D strafing, "
                    + "camera and passenger yaw, opposite keys, diagonals, vanilla and custom speed, all boat variants, "
                    + "real and simulated Jump Boost, Speed isolation, player jump curves, water/ground/platform "
                    + "takeoff and landing, held Jump, ceilings, live toggles, configuration and client/server isolation");
        } finally {
            client.player.stopRiding();
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
            ConfigUtils.readConfigBase(saved, "options", BetterMovingConfigs.OPTIONS);
            client.player.clearStatusEffects();
            effects.forEach(client.player::addStatusEffect);
            client.player.input = input;
            client.player.getAbilities().flying = flying;
            client.player.setPosition(position);
            client.player.setVelocity(velocity);
            client.player.setYaw(yaw);
            client.player.setOnGround(grounded);
        }
    }

    private static void verifyConfiguration() {
        check(!BetterMovingConfigs.BOAT_PLAYER_CONTROLS.getDefaultBooleanValue(), "Controls must default off");
        check(BetterMovingConfigs.BOAT_PLAYER_CONTROLS.getKeybind().getStringValue().isEmpty(),
                "Controls must default unbound");
        check(BetterMovingConfigs.ALL_HOTKEYS.contains(BetterMovingConfigs.BOAT_PLAYER_CONTROLS)
                        && BetterMovingConfigs.GUI_OPTIONS.contains(BetterMovingConfigs.BOAT_PLAYER_CONTROLS),
                "Controls must be registered in the GUI and hotkeys");
        BetterMovingConfigs.BOAT_PLAYER_CONTROLS.setBooleanValue(true);
        BetterMovingConfigs.BOAT_PLAYER_CONTROLS.getKeybind().setValueFromString("LEFT_ALT,B");
        JsonObject serialized = new JsonObject();
        ConfigUtils.writeConfigBase(serialized, "options", BetterMovingConfigs.OPTIONS);
        BetterMovingConfigs.BOAT_PLAYER_CONTROLS.setBooleanValue(false);
        BetterMovingConfigs.BOAT_PLAYER_CONTROLS.getKeybind().setValueFromString("");
        ConfigUtils.readConfigBase(serialized, "options", BetterMovingConfigs.OPTIONS);
        check(BetterMovingConfigs.BOAT_PLAYER_CONTROLS.getBooleanValue(), "Controls toggle did not persist");
        check("LEFT_ALT,B".equals(BetterMovingConfigs.BOAT_PLAYER_CONTROLS.getKeybind().getStringValue()),
                "Controls hotkey did not persist");
        BetterMovingConfigs.BOAT_PLAYER_CONTROLS.getKeybind().setValueFromString("");
    }

    private static void verifyInputs(MinecraftClient client, BlockPos floor) {
        for (BoatEntity.Type type : BoatEntity.Type.values()) {
            for (boolean chest : new boolean[] {false, true}) {
                BoatEntity boat = mount(client, floor, type, chest);
                try {
                    for (float yaw : new float[] {0, 90, -123}) {
                        Vec3d forward = paddle(client, boat, yaw, false, false, true, false);
                        Vec3d left = paddle(client, boat, yaw, true, false, false, false);
                        Vec3d right = paddle(client, boat, yaw, false, true, false, false);
                        close("Left strafe matches forward speed", forward.length(), left.length());
                        close("Right strafe matches forward speed", forward.length(), right.length());
                        close("Strafe must be perpendicular to forward", 0, left.dotProduct(forward));
                        close("Left/right cancel X", 0, left.x + right.x);
                        close("Left/right cancel Z", 0, left.z + right.z);
                        Vec3d diagonal = paddle(client, boat, yaw, true, false, true, false);
                        close("Diagonal speed must not exceed forward speed", forward.length(), diagonal.length());
                        close("Opposite inputs cancel", 0,
                                paddle(client, boat, yaw, true, true, true, true).length());
                    }
                    Vec3d left = paddle(client, boat, 0, true, false, false, false);
                    close("A must strafe camera-left", 0.04F, left.x);
                    close("A must not move forward", 0, left.z);
                    BetterMovingConfigs.BOAT_PLAYER_CONTROLS.setBooleanValue(false);
                    boat.setYaw(0);
                    boat.setVelocity(Vec3d.ZERO);
                    boat.setInputs(true, false, false, false);
                    ((BoatMovementProbe) boat).bettermovingTest$updatePaddles();
                    check(boat.getYaw() < 0, "Disabling controls must restore vanilla A/D turning");
                    BetterMovingConfigs.BOAT_PLAYER_CONTROLS.setBooleanValue(true);
                } finally {
                    release(client, boat);
                }
            }
        }
    }

    private static Vec3d paddle(MinecraftClient client, BoatEntity boat, float yaw,
            boolean left, boolean right, boolean forward, boolean back) {
        client.player.setYaw(yaw);
        boat.setYaw(yaw);
        boat.setVelocity(Vec3d.ZERO);
        boat.setInputs(left, right, forward, back);
        ((BoatMovementProbe) boat).bettermovingTest$updatePaddles();
        boat.updatePassengerPosition(client.player);
        close("Paddles turned the boat", yaw, boat.getYaw());
        close("Paddles turned the camera", yaw, client.player.getYaw());
        return boat.getVelocity();
    }

    private static void verifyEquilibrium(MinecraftClient client, BlockPos floor) {
        for (Block surface : new Block[] {Blocks.WATER, Blocks.STONE, Blocks.ICE, Blocks.BLUE_ICE, Blocks.AIR}) {
            prepareSurface(client, floor, surface);
            for (boolean custom : new boolean[] {false, true}) {
                BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(custom);
                BetterMovingConfigs.SIMULATED_BOAT_TARGET_SPEED.setDoubleValue(24);
                double forward = equilibrium(client, floor, surface, false);
                double strafe = equilibrium(client, floor, surface, true);
                close("Strafing equilibrium must equal forward on " + surface, forward, strafe);
                if (custom) {
                    close("Custom strafe equilibrium on " + surface, 24, strafe);
                }
                client.player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 200, 9));
                BetterMovingConfigs.SIMULATE_POTION_EFFECTS.setBooleanValue(true);
                BetterMovingConfigs.SIMULATED_SPEED_POTION_LEVEL.setIntegerValue(100);
                close("Real/simulated Speed changed boat strafing", strafe, equilibrium(client, floor, surface, true));
                client.player.removeStatusEffect(StatusEffects.SPEED);
                BetterMovingConfigs.SIMULATE_POTION_EFFECTS.setBooleanValue(false);
            }
        }
        BetterMovingConfigs.SIMULATE_BOAT_SPEED.setBooleanValue(false);
    }

    private static double equilibrium(MinecraftClient client, BlockPos floor, Block surface, boolean strafe) {
        BoatEntity boat = mount(client, floor, BoatEntity.Type.OAK, false);
        boolean platform = surface == Blocks.AIR;
        double y = floor.getY() - (surface == Blocks.WATER ? 0.2 : 0);
        boat.setPosition(boat.getX(), y, boat.getZ());
        BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(platform);
        try {
            boat.setInputs(strafe, false, !strafe, false);
            for (int tick = 0; tick < 1400; tick++) {
                boat.setPosition(floor.getX() + 0.5, y, floor.getZ() + 0.5);
                boat.tick();
                boat.updatePassengerPosition(client.player);
            }
            return boat.getVelocity().horizontalLength() * 20;
        } finally {
            release(client, boat);
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
        }
    }

    private static void verifyJumps(MinecraftClient client, BlockPos floor) {
        prepareSurface(client, floor, Blocks.STONE);
        for (int realLevel : new int[] {0, 1, 3, 5}) {
            client.player.removeStatusEffect(StatusEffects.JUMP_BOOST);
            if (realLevel > 0) {
                client.player.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 200, realLevel - 1));
            }
            for (int simulatedLevel : new int[] {0, 2}) {
                BetterMovingConfigs.SIMULATE_POTION_EFFECTS.setBooleanValue(true);
                BetterMovingConfigs.SIMULATED_JUMP_BOOST_LEVEL.setIntegerValue(simulatedLevel);
                for (boolean override : new boolean[] {false, true}) {
                    BetterMovingConfigs.OVERRIDE_POTION_EFFECTS.setBooleanValue(override);
                    comparePlayerJump(client, floor);
                }
            }
        }
        client.player.removeStatusEffect(StatusEffects.JUMP_BOOST);
        BetterMovingConfigs.SIMULATE_POTION_EFFECTS.setBooleanValue(false);
        for (Block surface : new Block[] {Blocks.AIR, Blocks.STONE, Blocks.WATER}) {
            prepareSurface(client, floor, surface);
            BoatEntity boat = mount(client, floor, BoatEntity.Type.BAMBOO, true);
            boolean platform = surface == Blocks.AIR;
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(platform);
            try {
                for (int tick = 0; tick < 80; tick++) {
                    boat.tick();
                    boat.updatePassengerPosition(client.player);
                }
                double bottom = boat.getY();
                client.player.input.jumping = true;
                int launches = 0;
                boolean rising = false;
                for (int tick = 0; tick < 100; tick++) {
                    boat.tick();
                    boat.updatePassengerPosition(client.player);
                    boolean nowRising = boat.getVelocity().y > 0;
                    if (nowRising && !rising) {
                        launches++;
                    }
                    rising = nowRising;
                    check(boat.getY() >= bottom - 0.5, "Jump fell through its supporting surface");
                }
                check(launches >= 3 && launches <= 12, "Held Jump must repeat only after landing: " + launches);
                client.player.input.jumping = false;
                for (int tick = 0; tick < 100; tick++) {
                    boat.tick();
                    boat.updatePassengerPosition(client.player);
                }
                close("Released Jump must land on " + surface, bottom, boat.getY());
            } finally {
                client.player.input.jumping = false;
                release(client, boat);
                BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
            }
        }
        verifyCeilingAndToggles(client, floor);
    }

    private static void comparePlayerJump(MinecraftClient client, BlockPos floor) {
        client.player.setPosition(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
        client.player.setSprinting(false);
        client.player.setOnGround(true);
        client.player.setVelocity(0, ((LivingEntityJumpVelocityAccessor) client.player).bettermoving$getJumpVelocity(), 0);
        List<Double> reference = new ArrayList<>();
        for (int tick = 0; tick < 100; tick++) {
            client.player.tickMovement();
            reference.add(client.player.getY());
            if (client.player.isOnGround()) {
                break;
            }
        }
        check(reference.size() > 5 && reference.size() < 100, "Reference player jump did not land");
        BoatEntity boat = mount(client, floor, BoatEntity.Type.OAK, false);
        try {
            boat.setOnGround(true);
            client.player.input.jumping = true;
            for (int tick = 0; tick < reference.size(); tick++) {
                boat.tick();
                boat.updatePassengerPosition(client.player);
                client.player.input.jumping = false;
                close("Boat jump must match real player curve at tick " + tick, reference.get(tick), boat.getY());
            }
            check(boat.isOnGround(), "Boat jump did not land with the reference player");
        } finally {
            client.player.input.jumping = false;
            release(client, boat);
        }
    }

    private static void verifyCeilingAndToggles(MinecraftClient client, BlockPos floor) {
        prepareSurface(client, floor, Blocks.STONE);
        for (BlockPos pos : BlockPos.iterate(floor.add(-2, 1, -2), floor.add(2, 1, 2))) {
            client.world.setBlockState(pos, Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
        }
        BoatEntity boat = mount(client, floor, BoatEntity.Type.OAK, false);
        try {
            boat.setOnGround(true);
            client.player.input.jumping = true;
            for (int tick = 0; tick < 20; tick++) {
                boat.tick();
                boat.updatePassengerPosition(client.player);
                client.player.input.jumping = false;
                check(boat.getBoundingBox().maxY <= floor.getY() + 1 + 1.0E-6, "Jump passed through ceiling");
            }
            check(boat.isOnGround(), "Ceiling collision did not allow landing");
            BetterMovingConfigs.BOAT_CAMERA_STEERING.setBooleanValue(false);
            client.player.input.jumping = true;
            boat.tick();
            close("Camera steering prerequisite must disable jumping", floor.getY(), boat.getY());
            BetterMovingConfigs.BOAT_CAMERA_STEERING.setBooleanValue(true);
            BetterMovingConfigs.BOAT_PLAYER_CONTROLS.setBooleanValue(false);
            boat.tick();
            close("Disabled controls must not jump", floor.getY(), boat.getY());
            BetterMovingConfigs.BOAT_PLAYER_CONTROLS.setBooleanValue(true);
            boat.setPosition(boat.getX(), floor.getY() + 5, boat.getZ());
            boat.setOnGround(false);
            boat.setVelocity(Vec3d.ZERO);
            boat.tick();
            check(boat.getVelocity().y < 0, "Jump must not launch in midair");
        } finally {
            client.player.input.jumping = false;
            release(client, boat);
        }
    }

    private static void verifyIsolation(MinecraftClient client, BlockPos floor) {
        OtherClientPlayerEntity remote = new OtherClientPlayerEntity(client.world,
                new GameProfile(UUID.randomUUID(), "BoatControlsProbe"));
        BoatEntity boat = new BoatEntity(client.world, floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
        try {
            boat.setInputs(true, false, false, false);
            ((BoatMovementProbe) boat).bettermovingTest$updatePaddles();
            close("Empty boat changed", 0, boat.getVelocity().length());
            check(remote.startRiding(boat, true), "Cannot mount remote driver");
            check(client.player.startRiding(boat, true), "Cannot mount second passenger");
            ((BoatMovementProbe) boat).bettermovingTest$updatePaddles();
            check(boat.getYaw() < 0 && boat.getVelocity().horizontalLength() < 0.006,
                    "Remote driver/local second passenger must retain vanilla turning");
            client.player.stopRiding();
            remote.stopRiding();
            prepareSurface(client, floor, Blocks.STONE);
            check(client.player.startRiding(boat, true), "Cannot mount jump driver-change probe");
            client.player.input.jumping = true;
            boat.setOnGround(true);
            boat.tick();
            check(boat.getVelocity().y > 0, "Driver-change probe must start a jump");
            client.player.stopRiding();
            check(remote.startRiding(boat, true), "Cannot replace the local driver");
            boat.tick();
            remote.stopRiding();
            check(client.player.startRiding(boat, true), "Cannot remount the local driver");
            boat.setPosition(boat.getX(), floor.getY() + 5, boat.getZ());
            boat.setOnGround(false);
            boat.setVelocity(Vec3d.ZERO);
            boat.tick();
            check(boat.getVelocity().y < 0, "Remounting resumed a stale jump from the previous driver session");
        } finally {
            client.player.input.jumping = false;
            client.player.stopRiding();
            remote.stopRiding();
            boat.discard();
        }
    }

    private static void verifyServerIsolation(MinecraftClient client) {
        client.getServer().submit(() -> {
            BoatEntity boat = new BoatEntity(client.getServer().getOverworld(), 0, 256, 0);
            ArmorStandEntity rider = new ArmorStandEntity(client.getServer().getOverworld(), 0, 256, 0);
            try {
                check(rider.startRiding(boat, true), "Cannot mount server boat");
                boat.setInputs(true, false, false, false);
                ((BoatMovementProbe) boat).bettermovingTest$updatePaddles();
                check(boat.getYaw() < 0 && boat.getVelocity().horizontalLength() < 0.006,
                        "Server boat must retain vanilla turning");
            } finally {
                rider.stopRiding();
                boat.discard();
                rider.discard();
            }
        }).join();
    }

    private static BoatEntity mount(MinecraftClient client, BlockPos floor, BoatEntity.Type type, boolean chest) {
        client.player.stopRiding();
        client.player.setPosition(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
        client.player.setYaw(0);
        BoatEntity boat = chest
                ? new ChestBoatEntity(client.world, floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5)
                : new BoatEntity(client.world, floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
        boat.setVariant(type);
        check(client.player.startRiding(boat, true), "Cannot mount local boat controls probe");
        return boat;
    }

    private static void release(MinecraftClient client, BoatEntity boat) {
        client.player.stopRiding();
        boat.discard();
    }

    private static void prepareSurface(MinecraftClient client, BlockPos floor, Block surface) {
        for (BlockPos pos : BlockPos.iterate(floor.add(-4, -2, -4), floor.add(4, 8, 4))) {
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
}
