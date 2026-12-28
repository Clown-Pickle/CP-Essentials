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
 
    private static final long REQUEST_TIMEOUT = 60_000L;
 
    // Recipient UUID -> teleport request
    private static final Map<UUID, TeleportRequest> REQUESTS =
            new HashMap<>();
 
    private record TeleportRequest(
            UUID senderId,
            String senderName,
            long expiresAt
    ) {}
 
    public static void register() {
 
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {
 
                    // =====================================
                    // /tpa <player>
                    // =====================================
 
                    dispatcher.register(
                            Commands.literal("tpa")
                                    .then(
                                            Commands.argument(
                                                    "player",
                                                    StringArgumentType.word()
                                            ).executes(ctx -> {
 
                                                ServerPlayer sender =
                                                        ctx.getSource()
                                                                .getPlayerOrException();
 
                                                if (isJailed(sender)) {
                                                    sender.sendSystemMessage(
                                                            Component.literal(
                                                                    "You cannot use TPA while jailed."
                                                            )
                                                    );
                                                    return 0;
                                                }
 
                                                String playerName =
                                                        StringArgumentType.getString(
                                                                ctx,
                                                                "player"
                                                        );
 
                                                MinecraftServer server =
                                                        ctx.getSource().getServer();
 
                                                ServerPlayer target =
                                                        findPlayer(server, playerName);
 
                                                if (target == null) {
                                                    sender.sendSystemMessage(
                                                            Component.literal(
                                                                    "That player is not online."
                                                            )
                                                    );
                                                    return 0;
                                                }
 
                                                if (sender.getUUID().equals(
                                                        target.getUUID()
                                                )) {
                                                    sender.sendSystemMessage(
                                                            Component.literal(
                                                                    "You cannot send a TPA request to yourself."
                                                            )
                                                    );
                                                    return 0;
                                                }
 
                                                if (isJailed(target)) {
                                                    sender.sendSystemMessage(
                                                            Component.literal(
                                                                    "That player is currently jailed."
                                                            )
                                                    );
                                                    return 0;
                                                }
 
                                                String senderName =
                                                        sender.getName().getString();
 
                                                REQUESTS.put(
                                                        target.getUUID(),
                                                        new TeleportRequest(
                                                                sender.getUUID(),
                                                                senderName,
                                                                System.currentTimeMillis()
                                                                        + REQUEST_TIMEOUT
                                                        )
                                                );
 
                                                sender.sendSystemMessage(
                                                        Component.literal(
                                                                "Teleport request sent to "
                                                                        + target.getName().getString()
                                                        )
                                                );
 
                                                // Show who sent the request
                                                target.sendSystemMessage(
                                                        Component.literal(
                                                                "Teleport Request"
                                                        ).withStyle(style ->
                                                                style.withColor(0x55FFFF)
                                                        )
                                                );
 
                                                target.sendSystemMessage(
                                                        Component.literal(
                                                                senderName
                                                                        + " wants to teleport to you!"
                                                        ).withStyle(style ->
                                                                style.withColor(0xFFFF55)
                                                        )
                                                );
 
                                                target.sendSystemMessage(
                                                        Component.literal(
                                                                "This request expires in 60 seconds."
                                                        ).withStyle(style ->
                                                                style.withColor(0xAAAAAA)
                                                        )
                                                );
 
                                                // Clickable buttons
                                                Component acceptButton =
                                                        Component.literal("[ACCEPT]")
                                                                .withStyle(style -> style
                                                                        .withColor(0x55FF55)
                                                                        .withClickEvent(
                                                                                new ClickEvent.RunCommand(
                                                                                        "/tpaccept"
                                                                                )
                                                                        )
                                                                        .withHoverEvent(
                                                                                new HoverEvent.ShowText(
                                                                                        Component.literal(
                                                                                                "Accept request from "
                                                                                                        + senderName
                                                                                        )
                                                                                )
                                                                        )
                                                                );
 
                                                Component declineButton =
                                                        Component.literal("[DECLINE]")
                                                                .withStyle(style -> style
                                                                        .withColor(0xFF5555)
                                                                        .withClickEvent(
                                                                                new ClickEvent.RunCommand(
                                                                                        "/tpdecline"
                                                                                )
                                                                        )
                                                                        .withHoverEvent(
                                                                                new HoverEvent.ShowText(
                                                                                        Component.literal(
                                                                                                "Decline request from "
                                                                                                        + senderName
                                                                                        )
                                                                                )
                                                                        )
                                                                );
 
                                                target.sendSystemMessage(
                                                        Component.literal("")
                                                                .append(acceptButton)
                                                                .append(Component.literal("  "))
                                                                .append(declineButton)
                                                );
 
                                                return 1;
                                            })
                                    )
                    );
 
                    // =====================================
                    // /tpaccept
                    // =====================================
 
                    dispatcher.register(
                            Commands.literal("tpaccept")
                                    .executes(ctx -> {
 
                                        ServerPlayer target =
                                                ctx.getSource()
                                                        .getPlayerOrException();
 
                                        TeleportRequest request =
                                                REQUESTS.remove(
                                                        target.getUUID()
                                                );
 
                                        if (request == null) {
                                            target.sendSystemMessage(
                                                    Component.literal(
                                                            "You have no pending teleport requests."
                                                    )
                                            );
                                            return 0;
                                        }
 
                                        if (System.currentTimeMillis()
                                                > request.expiresAt()) {
                                            target.sendSystemMessage(
                                                    Component.literal(
                                                            "Your teleport request has expired."
                                                    )
                                            );
                                            return 0;
                                        }
 
                                        MinecraftServer server =
                                                ctx.getSource().getServer();
 
                                        ServerPlayer sender =
                                                server.getPlayerList()
                                                        .getPlayer(
                                                                request.senderId()
                                                        );
 
                                        if (sender == null) {
                                            target.sendSystemMessage(
                                                    Component.literal(
                                                            "The requesting player is offline."
                                                    )
                                            );
                                            return 0;
                                        }
 
                                        if (isJailed(sender) || isJailed(target)) {
                                            target.sendSystemMessage(
                                                    Component.literal(
                                                            "Teleportation is blocked while jailed."
                                                    )
                                            );
                                            return 0;
                                        }
 
                                        ServerLevel destination =
                                                (ServerLevel) target.level();
                                                BackManager.remember(sender);
 
                                        sender.teleportTo(
                                                destination,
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
                                                        target.getName().getString()
                                                                + " accepted your teleport request!"
                                                ).withStyle(style ->
                                                        style.withColor(0x55FF55)
                                                )
                                        );
 
                                        target.sendSystemMessage(
                                                Component.literal(
                                                        "You accepted "
                                                                + request.senderName()
                                                                + "'s teleport request."
                                                ).withStyle(style ->
                                                        style.withColor(0x55FF55)
                                                )
                                        );
 
                                        return 1;
                                    })
                    );
 
                    // =====================================
                    // /tpdecline
                    // =====================================
 
                    dispatcher.register(
                            Commands.literal("tpdecline")
                                    .executes(ctx -> {
 
                                        ServerPlayer target =
                                                ctx.getSource()
                                                        .getPlayerOrException();
 
                                        TeleportRequest request =
                                                REQUESTS.remove(
                                                        target.getUUID()
                                                );
 
                                        if (request == null) {
                                            target.sendSystemMessage(
                                                    Component.literal(
                                                            "You have no pending teleport requests."
                                                    )
                                            );
                                            return 0;
                                        }
 
                                        MinecraftServer server =
                                                ctx.getSource().getServer();
 
                                        ServerPlayer sender =
                                                server.getPlayerList()
                                                        .getPlayer(
                                                                request.senderId()
                                                        );
 
                                        target.sendSystemMessage(
                                                Component.literal(
                                                        "You declined "
                                                                + request.senderName()
                                                                + "'s teleport request."
                                                ).withStyle(style ->
                                                        style.withColor(0xFF5555)
                                                )
                                        );
 
                                        if (sender != null) {
                                            sender.sendSystemMessage(
                                                    Component.literal(
                                                            target.getName().getString()
                                                                    + " declined your teleport request."
                                                    ).withStyle(style ->
                                                            style.withColor(0xFF5555)
                                                    )
                                            );
                                        }
 
                                        return 1;
                                    })
                    );
                }
        );
    }
 
    // =====================================
    // FIND ONLINE PLAYER
    // =====================================
 
    private static ServerPlayer findPlayer(
            MinecraftServer server,
            String username
    ) {
 
        for (ServerPlayer player :
                server.getPlayerList().getPlayers()) {
 
            if (player.getName().getString()
                    .equalsIgnoreCase(username)) {
 
                return player;
            }
        }
 
        return null;
    }
 
    // =====================================
    // JAIL RESTRICTIONS
    // =====================================
 
    private static boolean isJailed(ServerPlayer player) {
 
        return CPJailMod.getSentence(
                player.getUUID()
        ) != null
                && CPJailMod.remainingSeconds(
                        player.getUUID()
                ) > 0;
    }
}