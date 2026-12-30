package com.cpassistant.essentials;

import com.cpassistant.jail.CPJailMod;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;

public class SpawnCommands {

    public static void register() {

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {

                    dispatcher.register(
                            Commands.literal("spawn")
                                    .executes(ctx -> {

                                        ServerPlayer player =
                                                ctx.getSource()
                                                        .getPlayerOrException();

                                        // Prevent jailed players from escaping
                                        if (isJailed(player)) {

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "You cannot use /spawn while jailed."
                                                    )
                                            );

                                            return 0;
                                        }

                                        // Get the Minecraft server
                                        var server =
                                                ctx.getSource().getServer();

                                        // Get Overworld
                                        ServerLevel overworld =
                                                server.overworld();

                                        // Get configured world spawn
                                        var respawnData =
                                                overworld.getRespawnData();

                                        BlockPos spawn =
                                                respawnData.pos();

                                        // Resolve spawn dimension
                                        ServerLevel destination =
                                                server.getLevel(
                                                        respawnData.dimension()
                                                );

                                        if (destination == null) {

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "Spawn dimension is unavailable."
                                                    )
                                            );

                                            return 0;
                                        }

                                        // Save previous location for /back
                                        BackManager.remember(player);

                                        // Teleport to world spawn
                                        player.teleportTo(
                                                destination,
                                                spawn.getX() + 0.5,
                                                spawn.getY(),
                                                spawn.getZ() + 0.5,
                                                Set.of(),
                                                respawnData.yaw(),
                                                respawnData.pitch(),
                                                false
                                        );

                                        player.sendSystemMessage(
                                                Component.literal(
                                                        "Teleported to world spawn!"
                                                )
                                        );

                                        return 1;
                                    })
                    );
                }
        );
    }

    // =====================================
    // JAIL CHECK
    // =====================================

    private static boolean isJailed(
            ServerPlayer player
    ) {

        return CPJailMod.getSentence(
                player.getUUID()
        ) != null
                && CPJailMod.remainingSeconds(
                        player.getUUID()
                ) > 0;
    }
}