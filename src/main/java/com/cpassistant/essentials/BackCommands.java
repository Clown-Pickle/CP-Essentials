package com.cpassistant.essentials;

import com.cpassistant.jail.CPJailMod;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;

import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class BackCommands {

    private static final long COOLDOWN_MS = 10_000L;

    private static final Map<UUID, Long> cooldowns =
            new HashMap<>();

    public static void register() {

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {

                    dispatcher.register(
                            Commands.literal("back")
                                    .executes(ctx -> {

                                        ServerPlayer player =
                                                ctx.getSource()
                                                        .getPlayerOrException();

                                        if (isJailed(player)) {

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "You cannot use /back while jailed."
                                                    )
                                            );

                                            return 0;
                                        }

                                        BackManager.Location previous =
                                                BackManager.getLocation(
                                                        player.getUUID()
                                                );

                                        if (previous == null) {

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "You have no previous location saved."
                                                    )
                                            );

                                            return 0;
                                        }

                                        long now =
                                                System.currentTimeMillis();

                                        long last =
                                                cooldowns.getOrDefault(
                                                        player.getUUID(),
                                                        0L
                                                );

                                        if (last > 0 &&
                                                now - last < COOLDOWN_MS) {

                                            long remaining =
                                                    (COOLDOWN_MS - (now - last) + 999)
                                                            / 1000;

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "Please wait "
                                                                    + remaining
                                                                    + " seconds before using /back."
                                                    )
                                            );

                                            return 0;
                                        }

                                        ResourceKey<Level> dimension;

                                        try {

                                            dimension = ResourceKey.create(
                                                    Registries.DIMENSION,
                                                    Identifier.parse(
                                                            previous.dimension
                                                    )
                                            );

                                        } catch (Exception e) {

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "Your saved dimension is invalid."
                                                    )
                                            );

                                            return 0;
                                        }

                                        ServerLevel destination =
                                                ctx.getSource()
                                                        .getServer()
                                                        .getLevel(dimension);

                                        if (destination == null) {

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "Your previous dimension is unavailable."
                                                    )
                                            );

                                            return 0;
                                        }

                                        player.teleportTo(
                                                destination,
                                                previous.x,
                                                previous.y,
                                                previous.z,
                                                Set.of(),
                                                previous.yaw,
                                                previous.pitch,
                                                false
                                        );

                                        // Clear the previous destination.
                                        // Repeated /back won't create a loop.
                                        BackManager.setLocation(
                                                player.getUUID(),
                                                null
                                        );

                                        cooldowns.put(
                                                player.getUUID(),
                                                now
                                        );

                                        player.sendSystemMessage(
                                                Component.literal(
                                                        "Returned to your previous location!"
                                                )
                                        );

                                        return 1;
                                    })
                    );
                }
        );
    }

    private static boolean isJailed(ServerPlayer player) {

        return CPJailMod.getSentence(
                player.getUUID()
        ) != null
                && CPJailMod.remainingSeconds(
                        player.getUUID()
                ) > 0;
    }
}