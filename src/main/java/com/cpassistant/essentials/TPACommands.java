package com.cpassistant.essentials;

import com.cpassistant.jail.CPJailMod;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class TPACommands {

    private static final long TIMEOUT_MS = 60000L;

    private static final Map<UUID, Request> REQUESTS =
            new HashMap<>();

    private record Request(UUID sender, long expiresAt) {}

    public static void register() {

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {

                    dispatcher.register(
                            Commands.literal("tpa")
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).executes(ctx -> {

                                        ServerPlayer sender =
                                                ctx.getSource().getPlayerOrException();

                                        if (isJailed(sender)) {
                                            sender.sendSystemMessage(
                                                    Component.literal(
                                                            "You cannot use TPA while jailed."
                                                    )
                                            );
                                            return 0;
                                        }

                                        String name =
                                                StringArgumentType.getString(
                                                        ctx, "player"
                                                );

                                        MinecraftServer server =
                                                ctx.getSource().getServer();

                                        ServerPlayer target = null;

                                        for (ServerPlayer online :
                                                server.getPlayerList().getPlayers()) {

                                            if (online.getName().getString()
                                                    .equalsIgnoreCase(name)) {
                                                target = online;
                                                break;
                                            }
                                        }

                                        if (target == null) {
                                            sender.sendSystemMessage(
                                                    Component.literal(
                                                            "Player not found."
                                                    )
                                            );
                                            return 0;
                                        }

                                        if (target.getUUID().equals(sender.getUUID())) {
                                            sender.sendSystemMessage(
                                                    Component.literal(
                                                            "You cannot teleport to yourself."
                                                    )
                                            );
                                            return 0;
                                        }

                                        if (isJailed(target)) {
                                            sender.sendSystemMessage(
                                                    Component.literal(
                                                            "That player is jailed."
                                                    )
                                            );
                                            return 0;
                                        }

                                        REQUESTS.put(
                                                target.getUUID(),
                                                new Request(
                                                        sender.getUUID(),
                                                        System.currentTimeMillis() + TIMEOUT_MS
                                                )
                                        );

                                        sender.sendSystemMessage(
                                                Component.literal(
                                                        "Teleport request sent to "
                                                                + target.getName().getString()
                                                )
                                        );

                                        target.sendSystemMessage(
                                                Component.literal(
                                                        sender.getName().getString()
                                                                + " wants to teleport to you."
                                                )
                                        );

                                        target.sendSystemMessage(
                                                Component.literal("[ACCEPT]")
                                                        .withStyle(style ->
                                                                style.withColor(0x55FF55)
                                                                        .withClickEvent(
                                                                                new ClickEvent.RunCommand(
                                                                                        "/tpaccept"
                                                                                )
                                                                        )
                                                                        .withHoverEvent(
                                                                                new HoverEvent.ShowText(
                                                                                        Component.literal(
                                                                                                "Accept request"
                                                                                        )
                                                                                )
                                                        )
                                                        .append(Component.literal("  "))
                                                        .append(
                                                                Component.literal("[DECLINE]")
                                                                        .withStyle(style ->
                                                                                style.withColor(0xFF5555)
                                                                                        .withClickEvent(
                                                                                                new ClickEvent.RunCommand(
                                                                                                        "/tpdecline"
                                                                                                )
                                                                                        )
                                                                        )
                                                        )
                                        );

                                        return 1;
                                    }))
                    );

                    dispatcher.register(
                            Commands.literal("tpaccept")
                                    .executes(ctx -> {

                                        ServerPlayer target =
                                                ctx.getSource().getPlayerOrException();

                                        Request request =
                                                REQUESTS.remove(target.getUUID());

                                        if (request == null) {
                                            target.sendSystemMessage(
                                                    Component.literal(
                                                            "No pending teleport requests."
                                                    )
                                            );
                                            return 0;
                                        }

                                        if (System.currentTimeMillis() > request.expiresAt()) {
                                            target.sendSystemMessage(
                                                    Component.literal(
                                                            "Teleport request expired."
                                                    )
                                            );
                                            return 0;
                                        }

                                        MinecraftServer server =
                                                ctx.getSource().getServer();

                                        ServerPlayer sender =
                                                server.getPlayerList().getPlayer(
                                                        request.sender()
                                                );

                                        if (sender == null) {
                                            target.sendSystemMessage(
                                                    Component.literal(
                                                            "Requesting player is offline."
                                                    )
                                            );
                                            return 0;
                                        }

                                        if (isJailed(sender) || isJailed(target)) {
                                            target.sendSystemMessage(
                                                    Component.literal(
                                                            "Teleportation blocked while jailed."
                                                    )
                                            );
                                            return 0;
                                        }

                                        sender.teleportTo(
                                                (ServerLevel) target.level(),
                                                target.getX(),
                                                target.getY(),
                                                target.getZ(),
                                                Set.of(),
                                                target.getYRot(),
                                                target.getXRot(),
                                                false
                                        );

                                        sender.sendSystemMessage(
                                                Component.literal(
                                                        "Teleport request accepted!"
                                                )
                                        );

                                        target.sendSystemMessage(
                                                Component.literal(
                                                        "Teleport request accepted."
                                                )
                                        );

                                        return 1;
                                    })
                    );

                    dispatcher.register(
                            Commands.literal("tpdecline")
                                    .executes(ctx -> {

                                        ServerPlayer target =
                                                ctx.getSource().getPlayerOrException();

                                        Request request =
                                                REQUESTS.remove(target.getUUID());

                                        if (request == null) {
                                            target.sendSystemMessage(
                                                    Component.literal(
                                                            "No pending teleport requests."
                                                    )
                                            );
                                            return 0;
                                        }

                                        ServerPlayer sender =
                                                ctx.getSource().getServer()
                                                        .getPlayerList()
                                                        .getPlayer(request.sender());

                                        target.sendSystemMessage(
                                                Component.literal(
                                                        "Teleport request declined."
                                                )
                                        );

                                        if (sender != null) {
                                            sender.sendSystemMessage(
                                                    Component.literal(
                                                            target.getName().getString()
                                                                    + " declined your request."
                                                    )
                                            );
                                        }

                                        return 1;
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