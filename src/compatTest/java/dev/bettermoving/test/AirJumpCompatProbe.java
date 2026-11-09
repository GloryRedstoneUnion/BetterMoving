package dev.bettermoving.test;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.bettermoving.BetterMovingClient;
import dev.bettermoving.compat.JumpCooldownProbe;
import dev.bettermoving.compat.RiptideStateProbe;
import dev.bettermoving.config.BetterMovingConfigs;
import dev.bettermoving.config.FluidMovementModel;
import fi.dy.masa.malilib.config.ConfigUtils;
import fi.dy.masa.malilib.hotkeys.KeyAction;
import fi.dy.masa.malilib.hotkeys.KeybindMulti;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public final class AirJumpCompatProbe {
    private static final double TOLERANCE = 1.0E-6;

    private AirJumpCompatProbe() {
    }

    public static void verify(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        JsonObject savedOptions = new JsonObject();
        ConfigUtils.writeConfigBase(savedOptions, "options", BetterMovingConfigs.OPTIONS);
        Input originalInput = player.input;
        Vec3d originalPosition = player.getPos();
        Vec3d originalVelocity = player.getVelocity();
        boolean originalAllowFlying = player.getAbilities().allowFlying;
        boolean originalFlying = player.getAbilities().flying;
        boolean originalNoGravity = player.hasNoGravity();
        boolean originalOnGround = player.isOnGround();
        ItemStack originalChest = player.getEquippedStack(EquipmentSlot.CHEST).copy();
        StatusEffectInstance originalJump = player.getStatusEffect(StatusEffects.JUMP_BOOST);
        StatusEffectInstance originalSpeed = player.getStatusEffect(StatusEffects.SPEED);
        BlockPos floor = player.getBlockPos().withY(256);
        try {
            player.input = new Input();
            player.getAbilities().allowFlying = false;
            player.getAbilities().flying = false;
            player.equipStack(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.removeStatusEffect(StatusEffects.SPEED);
            BetterMovingConfigs.IGNORE_FLUID_PHYSICS.setBooleanValue(false);
            BetterMovingConfigs.VIRTUAL_PLATFORM.setBooleanValue(false);
            BetterMovingConfigs.VOID_PROTECTION_PLATFORM.setBooleanValue(false);
            BetterMovingConfigs.HOVER_WHEN_ELYTRA_UNPOWERED.setBooleanValue(false);
            BetterMovingConfigs.SIMULATE_POTION_EFFECTS.setBooleanValue(false);
            for (BlockPos pos : BlockPos.iterate(floor.add(-3, -1, -3), floor.add(3, 40, 3))) {
                client.world.setBlockState(pos,
                        (pos.getY() < floor.getY() ? Blocks.STONE : Blocks.AIR).getDefaultState(),
                        Block.NOTIFY_LISTENERS);
            }
            verifyConfiguration();
            verifyGroundAndAir(client, floor);
            verifyPotions(client, floor);
            verifyRestrictions(client, floor);
            verifyFluidModels(client, floor);
            verifyIsolation(client, floor);
            BetterMovingClient.LOGGER.info("Continuous air jumping checks passed: repeated real movement ticks, "
                    + "cooldown, release and live toggles, real/simulated Jump Boost and override, Speed isolation, "
                    + "ground/mining state, fluid models, riding/flight/Riptide, hotkey persistence, and server isolation");
        } finally {
            client.player = player;
            player.stopRiding();
            player.stopFallFlying();
            player.input = originalInput;
            player.getAbilities().allowFlying = originalAllowFlying;
            player.getAbilities().flying = originalFlying;
            player.setNoGravity(originalNoGravity);
            player.equipStack(EquipmentSlot.CHEST, originalChest);
            player.removeStatusEffect(StatusEffects.JUMP_BOOST);
            player.removeStatusEffect(StatusEffects.SPEED);
            if (originalJump != null) {
                player.addStatusEffect(new StatusEffectInstance(originalJump));
            }
            if (originalSpeed != null) {
                player.addStatusEffect(new StatusEffectInstance(originalSpeed));
            }
            ConfigUtils.readConfigBase(savedOptions, "options", BetterMovingConfigs.OPTIONS);
            player.setPosition(originalPosition);
            player.setVelocity(originalVelocity);
            player.setOnGround(originalOnGround);
            ((JumpCooldownProbe) player).bettermovingTest$setJumpCooldown(0);
            player.baseTick();
        }
    }

    private static void verifyConfiguration() {
        var option = BetterMovingConfigs.CONTINUOUS_AIR_JUMPING;
        check(!option.getDefaultBooleanValue(), "Air jumping must default to off");
        check(option.getKeybind().getDefaultStringValue().isEmpty(), "Air jump hotkey must default to unbound");
        check(BetterMovingConfigs.GUI_OPTIONS.contains(option), "Air jump option missing from GUI");
        check(BetterMovingConfigs.ALL_HOTKEYS.contains(option), "Air jump hotkey not registered");
        option.setBooleanValue(false);
        KeybindMulti keybind = (KeybindMulti) option.getKeybind();
        check(keybind.getCallback().onKeyAction(KeyAction.PRESS, keybind), "Air jump hotkey unhandled");
        check(option.getBooleanValue(), "Hotkey did not enable air jumping");
        keybind.setValueFromString("LEFT_ALT,J");
        JsonObject serialized = new JsonObject();
        ConfigUtils.writeConfigBase(serialized, "options", BetterMovingConfigs.OPTIONS);
        option.setBooleanValue(false);
        keybind.setValueFromString("");
        ConfigUtils.readConfigBase(serialized, "options", BetterMovingConfigs.OPTIONS);
        check(option.getBooleanValue() && "LEFT_ALT,J".equals(keybind.getStringValue()),
                "Air jump toggle or hotkey failed to persist");
        keybind.getCallback().onKeyAction(KeyAction.PRESS, keybind);
        check(!option.getBooleanValue(), "Hotkey did not disable air jumping");
        keybind.setValueFromString("");
    }

    private static void verifyGroundAndAir(MinecraftClient client, BlockPos floor) {
        ClientPlayerEntity player = client.player;
        player.removeStatusEffect(StatusEffects.JUMP_BOOST);
        reset(player, floor, true);
        BetterMovingConfigs.CONTINUOUS_AIR_JUMPING.setBooleanValue(false);
        player.input.jumping = true;
        double y = player.getY();
        tick(player);
        double vanillaHeight = player.getY() - y;
        double vanillaVelocity = player.getVelocity().y;
        check(vanillaHeight > 0.4, "Vanilla reference did not jump from the ground");
        check(((JumpCooldownProbe) player).bettermovingTest$getJumpCooldown() == 10,
                "Disabled option changed vanilla jump cooldown");
        tick(player);
        check(player.getVelocity().y < vanillaVelocity, "Disabled option allowed a held airborne jump");

        reset(player, floor, false);
        player.input.jumping = true;
        ((JumpCooldownProbe) player).bettermovingTest$setJumpCooldown(9);
        tick(player);
        check(player.getVelocity().y < 0, "Disabled option allowed an airborne jump");
        check(((JumpCooldownProbe) player).bettermovingTest$getJumpCooldown() == 8,
                "Disabled option changed a pending cooldown");
        BetterMovingConfigs.CONTINUOUS_AIR_JUMPING.setBooleanValue(true);
        for (int i = 0; i < 25; ++i) {
            y = player.getY();
            tick(player);
            close("Repeated air jump displacement at tick " + i, vanillaHeight, player.getY() - y);
            close("Repeated air jump velocity at tick " + i, vanillaVelocity, player.getVelocity().y);
            check(!player.isOnGround(), "Air jump faked persistent ground state");
            check(((JumpCooldownProbe) player).bettermovingTest$getJumpCooldown() == 0,
                    "Enabled air jump retained a cooldown");
            close("Airborne mining penalty", 0.2, player.getBlockBreakingSpeed(Blocks.STONE.getDefaultState()));
        }
        player.input.jumping = false;
        for (int i = 0; i < 8; ++i) {
            double before = player.getVelocity().y;
            tick(player);
            check(player.getVelocity().y < before, "Releasing Jump did not resume normal gravity");
        }
        check(player.getVelocity().y < 0, "Released player did not begin falling");
        player.input.jumping = true;
        tick(player);
        close("Repress while falling", vanillaVelocity, player.getVelocity().y);
        BetterMovingConfigs.CONTINUOUS_AIR_JUMPING.setBooleanValue(false);
        tick(player);
        check(player.getVelocity().y < vanillaVelocity, "Disabling air jump did not immediately restore gravity");
        player.input.jumping = false;
        for (int i = 0; i < 100 && !player.isOnGround(); ++i) {
            tick(player);
        }
        check(player.isOnGround(), "Normal ground collisions did not resume after falling");

        BetterMovingConfigs.CONTINUOUS_AIR_JUMPING.setBooleanValue(true);
        reset(player, floor, false);
        player.setSprinting(true);
        player.input.jumping = true;
        player.setVelocity(0.3, -0.5, 0.4);
        tick(player);
        check(player.getVelocity().y > 0 && player.getVelocity().horizontalLength() > 0,
                "Air jump while moving failed or erased horizontal motion");
        reset(player, floor, false);
        player.input.jumping = false;
        tick(player);
        check(player.getVelocity().y < 0, "Air jump triggered without jump input");
    }

    private static void verifyPotions(MinecraftClient client, BlockPos floor) {
        ClientPlayerEntity player = client.player;
        int[][] cases = {{0, 0, 0, 0}, {2, 0, 0, 2}, {0, 3, 0, 3}, {3, 1, 0, 3},
                {3, 1, 1, 1}, {3, 0, 1, 0}};
        for (int[] sample : cases) {
            player.removeStatusEffect(StatusEffects.JUMP_BOOST);
            if (sample[0] > 0) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 200, sample[0] - 1));
            }
            BetterMovingConfigs.SIMULATE_POTION_EFFECTS.setBooleanValue(true);
            BetterMovingConfigs.SIMULATED_JUMP_BOOST_LEVEL.setIntegerValue(sample[1]);
            BetterMovingConfigs.OVERRIDE_POTION_EFFECTS.setBooleanValue(sample[2] == 1);
            for (boolean speed : new boolean[] {false, true}) {
                player.removeStatusEffect(StatusEffects.SPEED);
                if (speed) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 200, 3));
                }
                BetterMovingConfigs.SIMULATED_SPEED_POTION_LEVEL.setIntegerValue(speed ? 5 : 0);
                reset(player, floor, false);
                player.input.jumping = true;
                for (int i = 0; i < 3; ++i) {
                    double y = player.getY();
                    tick(player);
                    close("Jump Boost with real=" + sample[0] + ", simulated=" + sample[1]
                                    + ", override=" + sample[2] + ", Speed=" + speed,
                            0.42F + 0.1F * sample[3], player.getY() - y);
                }
            }
        }
        BetterMovingConfigs.SIMULATE_POTION_EFFECTS.setBooleanValue(false);
        reset(player, floor, false);
        player.input.jumping = true;
        double y = player.getY();
        tick(player);
        close("Disabled potion simulation preserves real Jump Boost III", 0.42F + 0.3F, player.getY() - y);
        player.removeStatusEffect(StatusEffects.JUMP_BOOST);
        player.removeStatusEffect(StatusEffects.SPEED);
    }

    private static void verifyRestrictions(MinecraftClient client, BlockPos floor) {
        ClientPlayerEntity player = client.player;
        reset(player, floor, false);
        BoatEntity boat = new BoatEntity(client.world, player.getX(), player.getY(), player.getZ());
        try {
            check(player.startRiding(boat, true), "Cannot mount air jump isolation boat");
            player.input.jumping = true;
            tick(player);
            check(player.getVelocity().y <= 0, "Air jump applied while riding");
        } finally {
            player.stopRiding();
            boat.discard();
        }
        reset(player, floor, false);
        player.getAbilities().flying = true;
        player.input.jumping = true;
        ((JumpCooldownProbe) player).bettermovingTest$setJumpCooldown(9);
        tick(player);
        check(player.getVelocity().y < 0.3, "Air jump replaced creative flight");
        // Vanilla skips jumping and clears the cooldown while creative flying.
        check(((JumpCooldownProbe) player).bettermovingTest$getJumpCooldown() == 0,
                "Air jump changed vanilla creative flight cooldown");
        player.getAbilities().flying = false;

        reset(player, floor, false);
        player.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        player.startFallFlying();
        player.input.jumping = true;
        ((JumpCooldownProbe) player).bettermovingTest$setJumpCooldown(9);
        tick(player);
        check(player.isFallFlying(), "Air jump ended Elytra flight");
        check(((JumpCooldownProbe) player).bettermovingTest$getJumpCooldown() == 8,
                "Air jump altered Elytra flight cooldown");
        player.stopFallFlying();
        player.equipStack(EquipmentSlot.CHEST, ItemStack.EMPTY);

        reset(player, floor, false);
        player.useRiptide(20);
        // Vanilla supplies the spin flag through server metadata, not useRiptide on the client.
        player.getDataTracker().set(RiptideStateProbe.bettermovingTest$getLivingFlags(), (byte) 4);
        check(player.isUsingRiptide(), "Air jump isolation fixture is not using Riptide");
        player.input.jumping = true;
        ((JumpCooldownProbe) player).bettermovingTest$setJumpCooldown(9);
        tick(player);
        check(((JumpCooldownProbe) player).bettermovingTest$getJumpCooldown() == 8,
                "Air jump altered Riptide cooldown");
        ((RiptideStateProbe) player).bettermovingTest$setRiptideTicks(0);
        player.getDataTracker().set(RiptideStateProbe.bettermovingTest$getLivingFlags(), (byte) 0);
    }

    private static void verifyFluidModels(MinecraftClient client, BlockPos floor) {
        ClientPlayerEntity player = client.player;
        for (var fluid : new net.minecraft.block.Block[] {Blocks.WATER, Blocks.LAVA}) {
            for (BlockPos pos : BlockPos.iterate(floor.add(-2, 0, -2), floor.add(2, 8, 2))) {
                client.world.setBlockState(pos, fluid.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
            for (FluidMovementModel model : FluidMovementModel.values()) {
                BetterMovingConfigs.IGNORE_FLUID_PHYSICS.setBooleanValue(true);
                BetterMovingConfigs.MODEL.setOptionListValue(model);
                reset(player, floor, false);
                player.input.jumping = true;
                double y = player.getY();
                tick(player);
                double displacement = player.getY() - y;
                if (model == FluidMovementModel.AIR) {
                    close("Air-rule fluid air jump", 0.42F, displacement);
                } else {
                    check(displacement < 0.1, "Air jump replaced water-rule swimming");
                }
                BetterMovingConfigs.IGNORE_FLUID_PHYSICS.setBooleanValue(false);
                reset(player, floor, false);
                player.input.jumping = true;
                y = player.getY();
                tick(player);
                check(player.getY() - y < 0.1, "Air jump replaced vanilla swimming");
            }
        }
        for (BlockPos pos : BlockPos.iterate(floor.add(-2, 0, -2), floor.add(2, 8, 2))) {
            client.world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
        }
        BetterMovingConfigs.IGNORE_FLUID_PHYSICS.setBooleanValue(false);
    }

    private static void verifyIsolation(MinecraftClient client, BlockPos floor) {
        ClientPlayerEntity player = client.player;
        reset(player, floor, false);
        player.input.jumping = true;
        client.player = null;
        try {
            tick(player);
            check(player.getVelocity().y < 0, "Air jump applied to an inactive client player");
        } finally {
            client.player = player;
        }
        OtherClientPlayerEntity remote = new OtherClientPlayerEntity(client.world,
                new GameProfile(UUID.randomUUID(), "AirJumpRemote"));
        remote.setPosition(player.getPos());
        verifyIsolatedEntity(remote);
        client.getServer().submit(() -> {
            ArmorStandEntity serverEntity = new ArmorStandEntity(client.getServer().getOverworld(), 0, 270, 0);
            try {
                verifyIsolatedEntity(serverEntity);
            } finally {
                serverEntity.discard();
            }
        }).join();
    }

    private static void verifyIsolatedEntity(LivingEntity entity) {
        entity.setOnGround(false);
        entity.setVelocity(Vec3d.ZERO);
        entity.setJumping(true);
        ((JumpCooldownProbe) entity).bettermovingTest$setJumpCooldown(9);
        entity.tickMovement();
        check(entity.getVelocity().y <= 0, "Air jump applied to remote/server entity");
        check(((JumpCooldownProbe) entity).bettermovingTest$getJumpCooldown() != 10,
                "Remote/server entity performed an air jump");
    }

    private static void reset(ClientPlayerEntity player, BlockPos floor, boolean ground) {
        player.setPosition(floor.getX() + 0.5, floor.getY() + (ground ? 0 : 4), floor.getZ() + 0.5);
        player.setVelocity(Vec3d.ZERO);
        player.setOnGround(ground);
        player.setNoGravity(false);
        player.setSprinting(false);
        player.setSneaking(false);
        player.setSwimming(false);
        player.setPose(EntityPose.STANDING);
        player.input.jumping = false;
        player.fallDistance = 0;
        ((JumpCooldownProbe) player).bettermovingTest$setJumpCooldown(0);
        player.baseTick();
    }

    private static void tick(ClientPlayerEntity player) {
        player.baseTick();
        player.tickMovement();
    }

    private static void close(String label, double expected, double actual) {
        check(Math.abs(expected - actual) < TOLERANCE, label + ": expected " + expected + " but got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
