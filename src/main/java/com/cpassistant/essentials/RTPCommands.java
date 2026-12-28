package com.cpassistant.essentials;

import com.cpassistant.jail.CPJailMod;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class RTPCommands {

    private static final long COOLDOWN = 300000L;

    private static final int MIN_DISTANCE = 500;
    private static final int MAX_DISTANCE = 5000;

    private static final int MAX_ATTEMPTS = 30;

    private static final Map<UUID, Long> cooldowns =
            new HashMap<>();

    public static void register() {

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {

                    dispatcher.register(
                            Commands.literal("rtp")
                                    .executes(ctx -> {

                                        ServerPlayer player =
                                                ctx.getSource()
                                                        .getPlayerOrException();

                                        if (isJailed(player)) {

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "You cannot RTP while jailed."
                                                    )
                                            );

                                            return 0;
                                        }

                                        long now = System.currentTimeMillis();

                                        long last = cooldowns.getOrDefault(
                                                player.getUUID(),
                                                0L
                                        );

                                        if (last > 0 && now - last < COOLDOWN) {

                                            long seconds =
                                                    (COOLDOWN - (now - last) + 999)
                                                            / 1000;

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "RTP cooldown: "
                                                                    + seconds
                                                                    + " seconds."
                                                    )
                                            );

                                            return 0;
                                        }

                                        ServerLevel world =
                                                ctx.getSource()
                                                        .getServer()
                                                        .overworld();

                                        int originX =
                                                player.getBlockX();

                                        int originZ =
                                                player.getBlockZ();

                                        ThreadLocalRandom random =
                                                ThreadLocalRandom.current();

                                        for (int attempt = 0;
                                             attempt < MAX_ATTEMPTS;
                                             attempt++) {

                                            double angle =
                                                    random.nextDouble()
                                                            * Math.PI * 2;

                                            int distance =
                                                    random.nextInt(
                                                            MIN_DISTANCE,
                                                            MAX_DISTANCE + 1
                                                    );

                                            int x = originX + (int) Math.round(
                                                    Math.cos(angle) * distance
                                            );

                                            int z = originZ + (int) Math.round(
                                                    Math.sin(angle) * distance
                                            );

                                            BlockPos column =
                                                    new BlockPos(x, 64, z);

                                            if (!world.getWorldBorder()
                                                    .isWithinBounds(column)) {
                                                continue;
                                            }

                                            // Load the destination chunk.
                                            world.getChunk(x >> 4, z >> 4);

                                            int y = world.getHeight(
                                                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                                    x,
                                                    z
                                            );

                                            if (y <= world.getMinY() + 1) {
                                                continue;
                                            }

                                            if (y >= world.getMaxY() - 2) {
                                                continue;
                                            }

                                            BlockPos feet =
                                                    new BlockPos(x, y, z);

                                            BlockPos ground =
                                                    feet.below();

                                            BlockPos head =
                                                    feet.above();

                                            BlockState groundState =
                                                    world.getBlockState(ground);

                                            BlockState feetState =
                                                    world.getBlockState(feet);

                                            BlockState headState =
                                                    world.getBlockState(head);

                                            if (groundState.isAir()) {
                                                continue;
                                            }

                                            if (!groundState.getFluidState()
                                                    .isEmpty()) {
                                                continue;
                                            }

                                            if (groundState.is(Blocks.MAGMA_BLOCK)
                                                    || groundState.is(Blocks.CACTUS)
                                                    || groundState.is(Blocks.CAMPFIRE)
                                                    || groundState.is(Blocks.SOUL_CAMPFIRE)
                                                    || groundState.is(Blocks.POWDER_SNOW)) {
                                                continue;
                                            }

                                            if (groundState.getCollisionShape(
                                                    world,
                                                    ground
                                            ).isEmpty()) {
                                                continue;
                                            }

                                            if (!feetState.isAir()
                                                    || !headState.isAir()) {
                                                continue;
                                            }

                                            if (!world.getFluidState(feet)
                                                    .isEmpty()) {
                                                continue;
                                            }

                                            if (!world.getFluidState(head)
                                                    .isEmpty()) {
                                                continue;
                                            }
                                            BackManager.remember(player);

                                            player.teleportTo(
                                                    world,
                                                    x + 0.5,
                                                    y,
                                                    z + 0.5,
                                                    Set.of(),
                                                    player.getYRot(),
                                                    player.getXRot(),
                                                    false
                                            );

                                            cooldowns.put(
                                                    player.getUUID(),
                                                    now
                                            );

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "Random teleport successful!"
                                                                    + " X: " + x
                                                                    + " Y: " + y
                                                                    + " Z: " + z
                                                    )
                                            );

                                            return 1;
                                        }

                                        player.sendSystemMessage(
                                                Component.literal(
                                                        "Could not find a safe location. "
                                                                + "Try again."
                                                )
                                        );

                                        return 0;
                                    })
                    );
                }
        );
    }

    private static boolean isJailed(ServerPlayer player) {

        return CPJailMod.getSentence(player.getUUID()) != null
                && CPJailMod.remainingSeconds(
                        player.getUUID()
                ) > 0;
    }
}