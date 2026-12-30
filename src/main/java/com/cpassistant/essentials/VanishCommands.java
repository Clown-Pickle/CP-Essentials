package com.cpassistant.essentials;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

public final class VanishCommands {

    private VanishCommands() {}

    public static void register() {

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {

                    dispatcher.register(
                            Commands.literal("vanish")
                                    .requires(source ->
                                            source.permissions().hasPermission(
                                                    Permissions.COMMANDS_MODERATOR
                                            )
                                    )

                                    .executes(ctx -> {
                                        ServerPlayer player =
                                                ctx.getSource()
                                                        .getPlayerOrException();

                                        boolean vanished =
                                                VanishManager.toggle(player);

                                        notifyPlayer(player, vanished);

                                        return 1;
                                    })

                                    .then(
                                            Commands.literal("on")
                                                    .executes(ctx -> {
                                                        ServerPlayer player =
                                                                ctx.getSource()
                                                                        .getPlayerOrException();

                                                        VanishManager.setVanished(
                                                                player,
                                                                true
                                                        );

                                                        notifyPlayer(player, true);

                                                        return 1;
                                                    })
                                    )

                                    .then(
                                            Commands.literal("off")
                                                    .executes(ctx -> {
                                                        ServerPlayer player =
                                                                ctx.getSource()
                                                                        .getPlayerOrException();

                                                        VanishManager.setVanished(
                                                                player,
                                                                false
                                                        );

                                                        notifyPlayer(player, false);

                                                        return 1;
                                                    })
                                    )
                    );
                }
        );
    }

    private static void notifyPlayer(
            ServerPlayer player,
            boolean vanished
    ) {

        player.sendSystemMessage(
                Component.literal(
                        vanished
                                ? "Vanish enabled."
                                : "Vanish disabled."
                )
        );
    }
}