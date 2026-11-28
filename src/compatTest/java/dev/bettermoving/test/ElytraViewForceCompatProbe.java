package dev.bettermoving.test;

import com.google.gson.JsonObject;
import dev.bettermoving.compat.RiptideStateProbe;
import dev.bettermoving.config.BetterMovingConfigs;
import dev.bettermoving.entity.ClientFireworkRocket;
import dev.bettermoving.physics.ClientRiptide;
import dev.bettermoving.physics.ElytraHover;
import fi.dy.masa.malilib.config.ConfigUtils;
import fi.dy.masa.malilib.hotkeys.KeyAction;
import fi.dy.masa.malilib.hotkeys.KeybindMulti;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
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
        ItemStack mainHand = player.getMainHandStack();
        ItemStack offHand = player.getOffHandStack();
        boolean onGround = player.isOnGround();
        boolean noGravity = player.hasNoGravity();
        boolean gliding = player.isFallFlying();
        boolean flying = player.getAbilities().flying;
        byte livingFlags = player.getDataTracker().get(RiptideStateProbe.bettermovingTest$getLivingFlags());
        float yaw = player.getYaw();
        float pitch = player.getPitch();
        try {
            verifyConfiguration();
            BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(false);
            BetterMovingConfigs.HOVER_WHEN_ELYTRA_UNPOWERED.setBooleanValue(false);
            BetterMovingConfigs.SIMULATE_ELYTRA_FIREWORK_SPEED.setBooleanValue(false);
            BetterMovingConfigs.IGNORE_LEVITATION_AND_SLOWNESS.setBooleanValue(false);
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
            BetterMovingConfigs.VOID_PROTECTION_PLATFORM.setBooleanValue(false);
            BetterMovingConfigs.CANCEL_ELYTRA_FIREWORK_ON_STOP.setBooleanValue(false);
            player.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            player.setOnGround(false);
            player.setNoGravity(true);
            player.getAbilities().flying = false;

            verifySustainedTurning(client);
            verifyFlightCase(client, 0.0F, 45.0F, new Vec3d(0.6, -0.05, 0.2));
            verifyFlightCase(client, 90.0F, 25.0F, new Vec3d(0.1, -0.3, 0.7));
            verifyFlightCase(client, -135.0F, -35.0F, new Vec3d(-0.4, 0.15, -0.3));
            verifyFlightCase(client, 0.0F, 0.0F, Vec3d.ZERO);
            verifyFlightCase(client, 90.0F, 0.0F, new Vec3d(20.0, 0.0, 0.0));
            verifyFlightCase(client, 180.0F, 90.0F, new Vec3d(2.0, 0.0, 1.0));
            verifyFlightCase(client, -90.0F, -90.0F, new Vec3d(0.0, -2.0, 1.0));
            verifyHoverAndFireworks(client);
            verifyRiptide(client);
            verifyNonGlidingIsolation(client);
            System.out.println("BetterMoving Elytra view-aligned steering checks passed: sustained turning without speed accumulation, post-drag speed preservation, zero/high speeds and reverse/vertical turns, hover with ordinary/infinite/custom-speed fireworks, custom-charge Riptide, default/hotkey/persistence, disabled and non-gliding behavior");
        } finally {
            BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(false);
            BetterMovingConfigs.HOVER_WHEN_ELYTRA_UNPOWERED.setBooleanValue(false);
            BetterMovingConfigs.SIMULATE_RIPTIDE_ANYWHERE.setBooleanValue(false);
            ClientRiptide.clearCharge(player);
            ClientRiptide.tick(client);
            player.clearActiveItem();
            ((RiptideStateProbe) player).bettermovingTest$setRiptideTicks(0);
            player.getDataTracker().set(RiptideStateProbe.bettermovingTest$getLivingFlags(), livingFlags);
            player.stopFallFlying();
            player.equipStack(EquipmentSlot.CHEST, chest);
            player.setStackInHand(Hand.MAIN_HAND, mainHand);
            player.setStackInHand(Hand.OFF_HAND, offHand);
            player.setPosition(position);
            player.setVelocity(velocity);
            player.setYaw(yaw);
            player.setPitch(pitch);
            player.setOnGround(onGround);
            player.setNoGravity(noGravity);
            player.getAbilities().flying = flying;
            ConfigUtils.readConfigBase(saved, "options", BetterMovingConfigs.OPTIONS);
            if (gliding) {
                player.startFallFlying();
            }
        }
    }

    private static void verifySustainedTurning(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        Vec3d startPosition = flightPosition(player);
        Vec3d velocity = new Vec3d(1.0, 0.0, 0.0);
        float[] pitches = {0.0F, 45.0F, -45.0F, 90.0F, -90.0F};
        for (int tick = 0; tick < 240; tick++) {
            player.setPosition(startPosition);
            player.setVelocity(velocity);
            player.setOnGround(false);
            player.setYaw(tick * 83.0F % 360.0F);
            player.setPitch(pitches[tick % pitches.length]);
            player.startFallFlying();
            BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(false);
            player.travel(Vec3d.ZERO);
            double calculatedSpeed = player.getVelocity().length();

            player.setPosition(startPosition);
            player.setVelocity(velocity);
            player.setOnGround(false);
            player.startFallFlying();
            BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(true);
            player.travel(Vec3d.ZERO);
            velocity = player.getVelocity();
            check(Math.abs(velocity.length() - calculatedSpeed) <= TOLERANCE,
                    "Turning must preserve calculated speed at tick " + tick
                            + ": expected " + calculatedSpeed + " but got " + velocity.length());
            check(velocity.crossProduct(player.getRotationVector()).length() <= TOLERANCE,
                    "Turning must immediately align the complete velocity at tick " + tick);
            check(velocity.dotProduct(player.getRotationVector()) >= 0.0,
                    "Turning must move forward along the look direction at tick " + tick);
        }
    }

    private static void verifyHoverAndFireworks(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(true);
        BetterMovingConfigs.HOVER_WHEN_ELYTRA_UNPOWERED.setBooleanValue(true);
        BetterMovingConfigs.INFINITE_ELYTRA_FIREWORKS.setBooleanValue(true);
        BetterMovingConfigs.CUSTOM_ELYTRA_FIREWORK_LIFETIME.setBooleanValue(true);
        BetterMovingConfigs.ELYTRA_FIREWORK_LIFETIME_FLIGHT_1.setIntegerValue(3);
        player.setPosition(flightPosition(player));
        player.setOnGround(false);
        player.startFallFlying();
        player.setVelocity(1.0, -0.5, 2.0);
        Vec3d position = player.getPos();
        player.travel(Vec3d.ZERO);
        assertVector("unpowered hover with view-aligned steering", Vec3d.ZERO, player.getVelocity());
        check(player.getPos().equals(position), "View-aligned steering must preserve unpowered hovering");

        for (boolean simulated : new boolean[] {false, true}) {
            for (boolean customSpeed : new boolean[] {false, true}) {
                BetterMovingConfigs.SIMULATE_ELYTRA_FIREWORK_SPEED.setBooleanValue(customSpeed);
                BetterMovingConfigs.SIMULATED_ELYTRA_FIREWORK_TARGET_SPEED.setDoubleValue(40.0);
                ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
                stack.getOrCreateSubNbt("Fireworks").putByte("Flight", (byte) 1);
                FireworkRocketEntity rocket = new FireworkRocketEntity(client.world, stack, player);
                if (simulated) {
                    ((ClientFireworkRocket) rocket).bettermoving$markLocalSimulation();
                }
                try {
                    for (int tick = 0; tick < 3; tick++) {
                        player.setPosition(flightPosition(player));
                        player.setOnGround(false);
                        player.startFallFlying();
                        player.setYaw(tick * 120.0F);
                        player.setPitch(tick == 1 ? 90.0F : -30.0F);
                        Vec3d startingVelocity = player.getVelocity();
                        rocket.tick();
                        if (customSpeed) {
                            Vec3d expected = startingVelocity.multiply(0.5)
                                    .add(player.getRotationVector());
                            assertVector("custom firework target speed before steering", expected, player.getVelocity());
                        }
                        check(!ElytraHover.shouldHover(player), "An active rocket must permit view-aligned flight");
                        verifyFlightCase(client, player.getYaw(), player.getPitch(), player.getVelocity());
                    }
                    if (simulated) {
                        rocket.tick();
                        check(rocket.isRemoved(), "Custom-lifetime infinite fireworks must expire while steering");
                    } else {
                        rocket.discard();
                    }
                    assertVector("hover after rocket propulsion ends", Vec3d.ZERO, player.getVelocity());
                    check(player.isFallFlying(), "Ending propulsion must retain the Elytra glide state");
                } finally {
                    rocket.discard();
                }
            }
        }
        BetterMovingConfigs.SIMULATE_ELYTRA_FIREWORK_SPEED.setBooleanValue(false);
        BetterMovingConfigs.HOVER_WHEN_ELYTRA_UNPOWERED.setBooleanValue(false);
    }

    private static void verifyRiptide(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(true);
        BetterMovingConfigs.HOVER_WHEN_ELYTRA_UNPOWERED.setBooleanValue(true);
        BetterMovingConfigs.SIMULATE_RIPTIDE_ANYWHERE.setBooleanValue(true);
        BetterMovingConfigs.CUSTOM_RIPTIDE_CHARGE_TIME.setBooleanValue(true);
        BetterMovingConfigs.RIPTIDE_CHARGE_TIME_TICKS.setIntegerValue(5);
        for (Hand hand : Hand.values()) {
            ItemStack trident = new ItemStack(Items.TRIDENT);
            trident.addEnchantment(Enchantments.RIPTIDE, 3);
            player.setStackInHand(hand, trident);
            player.setPosition(flightPosition(player));
            player.setVelocity(Vec3d.ZERO);
            player.setOnGround(false);
            player.startFallFlying();
            ((RiptideStateProbe) player).bettermovingTest$setRiptideTicks(0);
            check(client.interactionManager.interactItem(player, hand).isAccepted(),
                    "Riptide must charge with view-aligned steering and hover enabled");
            ((RiptideStateProbe) player).bettermovingTest$setItemUseTimeLeft(trident.getMaxUseTime() - 4);
            client.interactionManager.stopUsingItem(player);
            check(ElytraHover.shouldHover(player), "A short custom Riptide charge must remain unpowered");
            check(client.interactionManager.interactItem(player, hand).isAccepted(),
                    "Riptide must charge again after an insufficient charge");
            ((RiptideStateProbe) player).bettermovingTest$setItemUseTimeLeft(trident.getMaxUseTime() - 5);
            client.interactionManager.stopUsingItem(player);
            check(!ElytraHover.shouldHover(player) && player.getVelocity().length() > 0.0,
                    "A complete custom Riptide charge must resume powered flight");
            verifyFlightCase(client, 135.0F, 90.0F, player.getVelocity());
            verifyFlightCase(client, -45.0F, -60.0F, player.getVelocity());
            ((RiptideStateProbe) player).bettermovingTest$setRiptideTicks(1);
            player.tickMovement();
            assertVector("hover after custom-charge Riptide expires", Vec3d.ZERO, player.getVelocity());
            check(player.isFallFlying(), "Riptide expiry with steering must preserve the Elytra glide state");
            check(trident.getDamage() == 0, "View-aligned steering must preserve simulated trident durability");
        }
        BetterMovingConfigs.HOVER_WHEN_ELYTRA_UNPOWERED.setBooleanValue(false);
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
        Vec3d startPosition = flightPosition(player);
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
        Vec3d expected = player.getRotationVector().normalize().multiply(vanillaDampedVelocity.length());
        player.setPosition(startPosition);
        player.setVelocity(startingVelocity);
        player.setYaw(yaw);
        player.setPitch(pitch);
        player.setOnGround(false);
        player.startFallFlying();
        BetterMovingConfigs.ELYTRA_VIEW_ALIGNED_FORCE.setBooleanValue(true);
        player.travel(Vec3d.ZERO);
        assertVector("view-aligned Elytra velocity", expected, player.getVelocity());
    }

    private static void verifyNonGlidingIsolation(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        Vec3d startPosition = flightPosition(player);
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

    private static Vec3d flightPosition(ClientPlayerEntity player) {
        return new Vec3d(0.5, player.getWorld().getTopY() + 32.0, 0.5);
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
