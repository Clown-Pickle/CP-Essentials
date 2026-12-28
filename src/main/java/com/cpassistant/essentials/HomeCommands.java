package com.cpassistant.essentials;

import com.cpassistant.jail.CPJailMod;

import com.mojang.brigadier.arguments.StringArgumentType;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;

import net.minecraft.world.level.Level;

import java.util.Set;

public class HomeCommands {

    public static void register() {

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {

                    // /sethome <name>

                    dispatcher.register(
                            Commands.literal("sethome")
                                    .then(
                                            Commands.argument(
                                                    "name",
                                                    StringArgumentType.word()
                                            ).executes(ctx -> {

                                                ServerPlayer player =
                                                        ctx.getSource()
                                                                .getPlayerOrException();

                                                if (isJailed(player)) {
                                                    return deny(player);
                                                }

                                                String name =
                                                        StringArgumentType.getString(
                                                                ctx, "name"
                                                        );

                                                if (!name.matches("[a-zA-Z0-9_-]{1,24}")) {

                                                    player.sendSystemMessage(
                                                            Component.literal(
                                                                    "Invalid home name."
                                                            )
                                                    );

                                                    return 0;
                                                }

                                                if (!HomeManager.setHome(player, name)) {

                                                    player.sendSystemMessage(
                                                            Component.literal(
                                                                    "You have reached the 25-home limit."
                                                            )
                                                    );

                                                    return 0;
                                                }

                                                player.sendSystemMessage(
                                                        Component.literal(
                                                                "Home saved: " + name
                                                        )
                                                );

                                                return 1;
                                            })
                                    )
                    );

                    // /home and /home <name>

                    dispatcher.register(
                            Commands.literal("home")
                                    .executes(ctx -> {

                                        ServerPlayer player =
                                                ctx.getSource()
                                                        .getPlayerOrException();

                                        if (isJailed(player)) {
                                            return deny(player);
                                        }

                                        HomeGUI.open(player);

                                        return 1;
                                    })
                                    .then(
                                            Commands.argument(
                                                    "name",
                                                    StringArgumentType.word()
                                            ).executes(ctx -> {

                                                ServerPlayer player =
                                                        ctx.getSource()
                                                                .getPlayerOrException();

                                                if (isJailed(player)) {
                                                    return deny(player);
                                                }

                                                String name =
                                                        StringArgumentType.getString(
                                                                ctx, "name"
                                                        );

                                                return teleportHome(player, name);
                                            })
                                    )
                    );

                    // /delhome <name>

                    dispatcher.register(
                            Commands.literal("delhome")
                                    .then(
                                            Commands.argument(
                                                    "name",
                                                    StringArgumentType.word()
                                            ).executes(ctx -> {

                                                ServerPlayer player =
                                                        ctx.getSource()
                                                                .getPlayerOrException();

                                                String name =
                                                        StringArgumentType.getString(
                                                                ctx, "name"
                                                        );

                                                if (!HomeManager.deleteHome(
                                                        player.getUUID(), name
                                                )) {

                                                    player.sendSystemMessage(
                                                            Component.literal(
                                                                    "Home not found."
                                                            )
                                                    );

                                                    return 0;
                                                }

                                                player.sendSystemMessage(
                                                        Component.literal(
                                                                "Deleted home: " + name
                                                        )
                                                );

                                                return 1;
                                            })
                                    )
                    );

                    // /homeicon <home> <item>

                    dispatcher.register(
                            Commands.literal("homeicon")
                                    .then(
                                            Commands.argument(
                                                    "home",
                                                    StringArgumentType.word()
                                            ).then(
                                                    Commands.argument(
                                                            "item",
                                                            StringArgumentType.word()
                                                    ).executes(ctx -> {

                                                        ServerPlayer player =
                                                                ctx.getSource()
                                                                        .getPlayerOrException();

                                                        String homeName =
                                                                StringArgumentType.getString(
                                                                        ctx, "home"
                                                                );

                                                        String itemName =
                                                                StringArgumentType.getString(
                                                                        ctx, "item"
                                                                ).toLowerCase(
                                                                        java.util.Locale.ROOT
                                                                );

                                                        if (HomeManager.getHome(
                                                                player.getUUID(),
                                                                homeName
                                                        ) == null) {

                                                            player.sendSystemMessage(
                                                                    Component.literal(
                                                                            "Home not found."
                                                                    )
                                                            );

                                                            return 0;
                                                        }

                                                        if (!itemName.contains(":")) {
                                                            itemName = "minecraft:" + itemName;
                                                        }

                                                        Identifier itemId;

                                                        try {
                                                            itemId = Identifier.parse(itemName);
                                                        } catch (Exception e) {

                                                            player.sendSystemMessage(
                                                                    Component.literal(
                                                                            "Invalid item ID."
                                                                    )
                                                            );

                                                            return 0;
                                                        }

                                                        if (!BuiltInRegistries.ITEM
                                                                .containsKey(itemId)) {

                                                            player.sendSystemMessage(
                                                                    Component.literal(
                                                                            "That item does not exist."
                                                                    )
                                                            );

                                                            return 0;
                                                        }

                                                        HomeManager.setIcon(
                                                                player.getUUID(),
                                                                homeName,
                                                                itemId.toString()
                                                        );

                                                        player.sendSystemMessage(
                                                                Component.literal(
                                                                        "Updated " + homeName
                                                                                + " icon to "
                                                                                + itemId
                                                                )
                                                        );

                                                        return 1;
                                                    })
                                            )
                                    )
                    );
                }
        );
    }

    private static boolean isJailed(ServerPlayer player) {

        return CPJailMod.getSentence(player.getUUID()) != null
                && CPJailMod.remainingSeconds(player.getUUID()) > 0;
    }

    private static int deny(ServerPlayer player) {

        player.sendSystemMessage(
                Component.literal(
                        "You cannot teleport while jailed."
                )
        );

        return 0;
    }

    public static int teleportHome(
        ServerPlayer player,
        String name
) {

        HomeManager.Home home =
                HomeManager.getHome(
                        player.getUUID(),
                        name
                );

        if (home == null) {

            player.sendSystemMessage(
                    Component.literal(
                            "Home not found: " + name
                    )
            );

            return 0;
        }

        var server = player.level().getServer();

        if (server == null) {
            return 0;
        }

        ResourceKey<Level> dimension;

        try {

            dimension = ResourceKey.create(
                    Registries.DIMENSION,
                    Identifier.parse(home.dimension)
            );

        } catch (Exception e) {

            player.sendSystemMessage(
                    Component.literal(
                            "Invalid saved dimension."
                    )
            );

            return 0;
        }

        ServerLevel level = server.getLevel(dimension);

        if (level == null) {

            player.sendSystemMessage(
                    Component.literal(
                            "Home dimension is unavailable."
                    )
            );

            return 0;
        }
BackManager.remember(player);
        player.teleportTo(
                level,
                home.x,
                home.y,
                home.z,
                Set.of(),
                home.yaw,
                home.pitch,
                false
        );

        player.sendSystemMessage(
                Component.literal(
                        "Teleported to home: " + name
                )
        );

        return 1;
    }
}