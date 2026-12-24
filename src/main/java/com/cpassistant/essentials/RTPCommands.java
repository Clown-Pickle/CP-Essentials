package com.cpassistant.essentials;

import com.cpassistant.jail.CPJailMod;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class RTPCommands {

    private static final long COOLDOWN_MS = 300000L;

    private static final int MIN_DISTANCE = 1000;
    private static final int MAX_DISTANCE = 10000;
    private static final int MAX_ATTEMPTS = 30;

    private static final Map<UUID, Long> COOLDOWNS =
            new HashMap<>();

    private static final Random RANDOM = new Random();

    public static void register() {

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {

                    dispatcher.register(
                            Commands.literal("rtp")
                                    .executes(ctx -> {

                                        ServerPlayer player =
                                                ctx.getSource().getPlayerOrException();

                                        if (isJailed(player)) {
                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "You cannot RTP while jailed."
                                                    )
                                            );
                                            return 0;
                                        }

                                        long now = System.currentTimeMillis();

                                        long lastUse = COOLDOWNS.getOrDefault(
                                                player.getUUID(), 0L
                                        );

                                        long remaining =
                                                COOLDOWN_MS - (now - lastUse);

                                        if (remaining > 0) {
                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "RTP cooldown: "
                                                                    + (remaining / 1000)
                                                                    + " seconds remaining."
                                                    )
                                            );
                                            return 0;
                                        }

                                        ServerLevel world =
                                                ctx.getSource().getServer().overworld();

                                        for (int attempt = 0;
                                             attempt < MAX_ATTEMPTS;
                                             attempt++) {

                                            int distance =
                                                    MIN_DISTANCE + RANDOM.nextInt(
                                                            MAX_DISTANCE - MIN_DISTANCE + 1
                                                    );

                                            double angle =
                                                    RANDOM.nextDouble() * Math.PI * 2;

                                            int x = (int) Math.round(
                                                    Math.cos(angle) * distance
                                            );

                                            int z = (int) Math.round(
                                                    Math.sin(angle) * distance
                                            );

                                            int y = world.getHeight(
                                                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                                    x,
                                                    z
                                            );

                                            BlockPos ground =
                                                    new BlockPos(x, y - 1, z);

                                            if (world.getBlockState(ground)
                                                    .is(Blocks.LAVA)) {
                                                continue;
                                            }

                                            if (world.getBlockState(ground)
                                                    .is(Blocks.WATER)) {
                                                continue;
                                            }

                                            if (!world.getBlockState(ground)
                                                    .isCollisionShapeFullBlock(
                                                            world,
                                                            ground
                                                    )) {
                                                continue;
                                            }

                                            BlockPos feet =
                                                    new BlockPos(x, y, z);

                                            BlockPos head =
                                                    feet.above();

                                            if (!world.getBlockState(feet).isAir()
                                                    || !world.getBlockState(head).isAir()) {
                                                continue;
                                            }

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

                                            COOLDOWNS.put(
                                                    player.getUUID(),
                                                    now
                                            );

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "Random teleport successful! "
                                                                    + "X: " + x
                                                                    + " Y: " + y
                                                                    + " Z: " + z
                                                    )
                                            );

                                            return 1;
                                        }

                                        player.sendSystemMessage(
                                                Component.literal(
                                                        "Could not find a safe location. Try again."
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
                && CPJailMod.remainingSeconds(player.getUUID()) > 0;
    }
}