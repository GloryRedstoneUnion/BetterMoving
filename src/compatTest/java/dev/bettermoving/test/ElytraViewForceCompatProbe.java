package dev.bettermoving.test;

import com.google.gson.JsonObject;
import dev.bettermoving.config.BetterMovingConfigs;
import dev.bettermoving.physics.ElytraViewForcePolicy;
import fi.dy.masa.malilib.config.ConfigUtils;
import fi.dy.masa.malilib.hotkeys.KeyAction;
import fi.dy.masa.malilib.hotkeys.KeybindMulti;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;

public final class ElytraViewForceCompatProbe {
    private static final double TOLERANCE = 1.0E-7;

    private ElytraViewForceCompatProbe() {
    }

    public static void verify(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        JsonObject saved = new JsonObject();
        ConfigUtils.writeConfigBase(saved, "options", BetterMovingConfigs.OPTIONS);
        Vec3d position = player.getPos();
        Vec3d velocity = player.getVelocity();
        ItemStack chest = player.getEquippedStack(EquipmentSlot.CHEST);
        boolean onGround = player.isOnGround();
        boolean noGravity = player.hasNoGravity();
        boolean gliding = player.isFallFlying();
        float yaw = player.getYaw();
        float pitch = player.getPitch();
        try {
            verifyConfiguration();
            BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(false);
            BetterMovingConfigs.HOVER_WHEN_ELYTRA_UNPOWERED.setBooleanValue(false);
            BetterMovingConfigs.SIMULATE_ELYTRA_FIREWORK_SPEED.setBooleanValue(false);
            BetterMovingConfigs.IGNORE_LEVITATION_AND_SLOWNESS.setBooleanValue(false);
            player.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            player.setOnGround(false);
            player.setNoGravity(true);

            verifyFlightCase(client, 0.0F, 45.0F, new Vec3d(0.6, -0.05, 0.2));
            verifyFlightCase(client, 90.0F, 25.0F, new Vec3d(0.1, -0.3, 0.7));
            verifyFlightCase(client, -135.0F, -35.0F, new Vec3d(-0.4, 0.15, -0.3));
            verifyNonGlidingIsolation(client);
            System.out.println("BetterMoving Elytra view-aligned force checks passed: force magnitude, camera direction across pitches/yaws, default/hotkey/persistence, disabled and non-gliding behavior");
        } finally {
            BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(false);
            player.stopFallFlying();
            player.equipStack(EquipmentSlot.CHEST, chest);
            player.setPosition(position);
            player.setVelocity(velocity);
            player.setYaw(yaw);
            player.setPitch(pitch);
            player.setOnGround(onGround);
            player.setNoGravity(noGravity);
            ConfigUtils.readConfigBase(saved, "options", BetterMovingConfigs.OPTIONS);
            if (gliding) {
                player.startFallFlying();
            }
        }
    }

    private static void verifyConfiguration() {
        var option = BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE;
        check(!option.getDefaultBooleanValue(), "View-aligned Elytra force must default off");
        check(option.getKeybind().getStringValue().isEmpty(), "View-aligned Elytra force must default unbound");
        check(BetterMovingConfigs.GUI_OPTIONS.contains(option)
                        && BetterMovingConfigs.ALL_HOTKEYS.contains(option),
                "View-aligned Elytra force must be listed in MaLiLib and its hotkey registry");

        option.setBooleanValue(false);
        check(((KeybindMulti) option.getKeybind()).getCallback()
                        .onKeyAction(KeyAction.PRESS, option.getKeybind())
                        && option.getBooleanValue(),
                "The MaLiLib hotkey must enable view-aligned Elytra force");
        String binding = option.getKeybind().getStringValue();
        option.getKeybind().setValueFromString("F9");
        JsonObject json = new JsonObject();
        ConfigUtils.writeConfigBase(json, "options", BetterMovingConfigs.OPTIONS);
        option.setBooleanValue(false);
        option.getKeybind().setValueFromString("");
        ConfigUtils.readConfigBase(json, "options", BetterMovingConfigs.OPTIONS);
        check(option.getBooleanValue() && option.getKeybind().getStringValue().equals("F9"),
                "Toggle and hotkey must survive MaLiLib configuration serialization");
        option.setBooleanValue(false);
        option.getKeybind().setValueFromString(binding);
    }

    private static void verifyFlightCase(
            MinecraftClient client,
            float yaw,
            float pitch,
            Vec3d startingVelocity) {
        ClientPlayerEntity player = client.player;
        Vec3d startPosition = new Vec3d(0.5, 240.0, 0.5);
        player.stopFallFlying();
        player.setPosition(startPosition);
        player.setVelocity(startingVelocity);
        player.setYaw(yaw);
        player.setPitch(pitch);
        player.setOnGround(false);
        player.startFallFlying();
        check(player.isFallFlying(), "Probe player must be gliding before travel");

        BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(false);
        player.travel(Vec3d.ZERO);
        Vec3d vanillaDampedVelocity = player.getVelocity();
        Vec3d expected = ElytraViewForcePolicy.redirectDampedVelocity(
                startingVelocity, vanillaDampedVelocity, player.getRotationVector());
        check(expected.distanceTo(vanillaDampedVelocity) > TOLERANCE,
                "Probe orientation must produce a distinguishable redirected force");

        player.setPosition(startPosition);
        player.setVelocity(startingVelocity);
        player.setYaw(yaw);
        player.setPitch(pitch);
        player.setOnGround(false);
        player.startFallFlying();
        BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(true);
        player.travel(Vec3d.ZERO);
        assertVector("view-aligned Elytra force", expected, player.getVelocity());
    }

    private static void verifyNonGlidingIsolation(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        Vec3d startPosition = new Vec3d(0.5, 240.0, 0.5);
        Vec3d startingVelocity = new Vec3d(0.2, 0.1, -0.3);
        player.stopFallFlying();
        player.setPosition(startPosition);
        player.setVelocity(startingVelocity);
        player.setOnGround(false);
        BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(false);
        player.travel(Vec3d.ZERO);
        Vec3d vanillaVelocity = player.getVelocity();

        player.setPosition(startPosition);
        player.setVelocity(startingVelocity);
        player.setOnGround(false);
        BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(true);
        player.travel(Vec3d.ZERO);
        assertVector("non-gliding movement", vanillaVelocity, player.getVelocity());
    }

    private static void assertVector(String label, Vec3d expected, Vec3d actual) {
        if (expected.distanceTo(actual) > TOLERANCE) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
