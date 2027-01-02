
package com.cpassistant.essentials;

import com.cpassistant.jail.CPJailMod;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class ManualDiscordManager {

    private static final long REQUEST_LIFETIME = 5 * 60 * 1000L;
    private static final long REMINDER_INTERVAL = 20 * 60 * 10L;

    private static final Map<String, LinkRequest> REQUESTS =
            new ConcurrentHashMap<>();

    private static final ConcurrentLinkedQueue<String> REQUEST_QUEUE =
            new ConcurrentLinkedQueue<>();

    private static long ticks = 0;
    private static boolean initialized = false;

    private ManualDiscordManager() {
    }

    public static class LinkRequest {
        public String requestId;
        public String discordId;
        public String minecraftUUID;
        public String minecraftUsername;
        public String requestedBy;
        public long createdAt;
        public long expiresAt;

        public LinkRequest(
                String requestId,
                String discordId,
                ServerPlayer player,
                String requestedBy
        ) {
            this.requestId = requestId;
            this.discordId = discordId;
            this.minecraftUUID = player.getUUID().toString();
            this.minecraftUsername = player.getName().getString();
            this.requestedBy = requestedBy;
            this.createdAt = System.currentTimeMillis();
            this.expiresAt = createdAt + REQUEST_LIFETIME;
        }
    }

    // --------------------------------------------------
    // INITIALIZATION
    // --------------------------------------------------

    public static void register() {
        if (initialized) {
            return;
        }

        initialized = true;

        registerCommands();

        ServerTickEvents.END_SERVER_TICK.register(
                ManualDiscordManager::tick
        );

        System.out.println(
                "[CP Essentials] Manual Discord linking initialized."
        );
    }

    // --------------------------------------------------
    // COMMANDS
    // --------------------------------------------------

    private static void registerCommands() {

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {

                    dispatcher.register(
                            Commands.literal("manualdiscord")
                                    .requires(source ->
                                            source.permissions().hasPermission(
                                                    Permissions.COMMANDS_MODERATOR
                                            )
                                    )

                                    // /manualdiscord link <player> <discordId>
                                    .then(Commands.literal("link")
                                            .then(Commands.argument(
                                                    "player",
                                                    StringArgumentType.word()
                                            ).then(Commands.argument(
                                                    "discordId",
                                                    StringArgumentType.word()
                                            ).executes(ctx -> {

                                                String username =
                                                        StringArgumentType.getString(
                                                                ctx, "player"
                                                        );

                                                String discordId =
                                                        StringArgumentType.getString(
                                                                ctx, "discordId"
                                                        );

                                                ServerPlayer target =
                                                        findOnlinePlayer(
                                                                ctx.getSource().getServer(),
                                                                username
                                                        );

                                                if (target == null) {
                                                    return fail(
                                                            ctx.getSource(),
                                                            "That player must be online."
                                                    );
                                                }

                                                if (!isValidDiscordId(discordId)) {
                                                    return fail(
                                                            ctx.getSource(),
                                                            "Invalid Discord user ID."
                                                    );
                                                }

                                                if (CPJailMod.getLinkedDiscordId(
                                                        target.getUUID()
                                                ) != null) {
                                                    return fail(
                                                            ctx.getSource(),
                                                            "That Minecraft account is already linked."
                                                    );
                                                }

                                                if (hasPendingRequest(
                                                        target.getUUID(),
                                                        discordId
                                                )) {
                                                    return fail(
                                                            ctx.getSource(),
                                                            "A linking request already exists."
                                                    );
                                                }

                                                String moderator =
                                                        ctx.getSource().getPlayer() == null
                                                                ? "Console"
                                                                : ctx.getSource()
                                                                .getPlayer()
                                                                .getName()
                                                                .getString();

                                                LinkRequest request =
                                                        createRequest(
                                                                discordId,
                                                                target,
                                                                moderator
                                                        );

                                                if (request == null) {
                                                    return fail(
                                                            ctx.getSource(),
                                                            "Could not create the linking request."
                                                    );
                                                }

                                                target.sendSystemMessage(
                                                        Component.literal(
                                                                "An administrator has requested "
                                                                        + "to link your account "
                                                                        + "to Discord."
                                                        )
                                                );

                                                target.sendSystemMessage(
                                                        Component.literal(
                                                                "Check your Discord direct messages "
                                                                        + "for an approval request."
                                                        )
                                                );

                                                return success(
                                                        ctx.getSource(),
                                                        "Link request created for "
                                                                + username
                                                                + ". Request ID: "
                                                                + request.requestId
                                                );

                                            }))))

                                    // /manualdiscord unlink <player>
                                    .then(Commands.literal("unlink")
                                            .then(Commands.argument(
                                                    "player",
                                                    StringArgumentType.word()
                                            ).executes(ctx -> {

                                                String username =
                                                        StringArgumentType.getString(
                                                                ctx, "player"
                                                        );

                                                ServerPlayer target =
                                                        findOnlinePlayer(
                                                                ctx.getSource().getServer(),
                                                                username
                                                        );

                                                if (target == null) {
                                                    return fail(
                                                            ctx.getSource(),
                                                            "That player must be online."
                                                    );
                                                }

                                                String discordId =
                                                        CPJailMod.getLinkedDiscordId(
                                                                target.getUUID()
                                                        );

                                                if (discordId == null) {
                                                    return fail(
                                                            ctx.getSource(),
                                                            "That player is not linked."
                                                    );
                                                }

                                                CPJailMod.unlinkDiscord(discordId);

                                                target.sendSystemMessage(
                                                        Component.literal(
                                                                "Your Discord account link "
                                                                        + "has been removed by staff."
                                                        )
                                                );

                                                return success(
                                                        ctx.getSource(),
                                                        "Unlinked " + username + "."
                                                );

                                            })))

                                    // /manualdiscord info <player>
                                    .then(Commands.literal("info")
                                            .then(Commands.argument(
                                                    "player",
                                                    StringArgumentType.word()
                                            ).executes(ctx -> {

                                                String username =
                                                        StringArgumentType.getString(
                                                                ctx, "player"
                                                        );

                                                ServerPlayer target =
                                                        findOnlinePlayer(
                                                                ctx.getSource().getServer(),
                                                                username
                                                        );

                                                if (target == null) {
                                                    return fail(
                                                            ctx.getSource(),
                                                            "That player must be online."
                                                    );
                                                }

                                                String discordId =
                                                        CPJailMod.getLinkedDiscordId(
                                                                target.getUUID()
                                                        );

                                                String message =
                                                        discordId == null
                                                                ? username + " is not linked."
                                                                : username
                                                                + " is linked to Discord ID "
                                                                + discordId + ".";

                                                return success(
                                                        ctx.getSource(),
                                                        message
                                                );

                                            })))

                                    // /manualdiscord list
                                    .then(Commands.literal("list")
                                            .executes(ctx -> {

                                                int count = 0;

                                                ctx.getSource().sendSuccess(
                                                        () -> Component.literal(
                                                                "Online Discord account links:"
                                                        ),
                                                        false
                                                );

                                                for (ServerPlayer player :
                                                        ctx.getSource()
                                                                .getServer()
                                                                .getPlayerList()
                                                                .getPlayers()) {

                                                    String discordId =
                                                            CPJailMod.getLinkedDiscordId(
                                                                    player.getUUID()
                                                            );

                                                    if (discordId != null) {
                                                        count++;

                                                        String line =
                                                                player.getName().getString()
                                                                        + " -> " + discordId;

                                                        ctx.getSource().sendSuccess(
                                                                () -> Component.literal(line),
                                                                false
                                                        );
                                                    }
                                                }

                                                final int total = count;

                                                ctx.getSource().sendSuccess(
                                                        () -> Component.literal(
                                                                "Linked online players: " + total
                                                        ),
                                                        false
                                                );

                                                return 1;

                                            }))
                    );
                }
        );
    }

    // --------------------------------------------------
    // REQUEST CREATION
    // --------------------------------------------------

    private static LinkRequest createRequest(
            String discordId,
            ServerPlayer player,
            String moderator
    ) {
        String requestId = UUID.randomUUID().toString();

        LinkRequest request = new LinkRequest(
                requestId,
                discordId,
                player,
                moderator
        );

        REQUESTS.put(requestId, request);
        REQUEST_QUEUE.add(requestId);

        return request;
    }

    // --------------------------------------------------
    // DISCORD BRIDGE API
    // --------------------------------------------------

    /**
     * Returns the next pending request for the Discord bot.
     * The request remains pending until approved, declined,
     * or expired.
     */
    public static LinkRequest pollRequest() {

        while (true) {
            String requestId = REQUEST_QUEUE.poll();

            if (requestId == null) {
                return null;
            }

            LinkRequest request = REQUESTS.get(requestId);

            if (request == null || isExpired(request)) {
                REQUESTS.remove(requestId);
                continue;
            }

            return request;
        }
    }

    /**
     * Allows the Discord bot to approve or decline a request.
     */
    public static boolean decideRequest(
            MinecraftServer server,
            String requestId,
            boolean approved
    ) {
        LinkRequest request = REQUESTS.remove(requestId);

        if (request == null || isExpired(request)) {
            return false;
        }

        if (!approved) {
            notifyModerator(
                    server,
                    request,
                    "The Discord linking request was declined."
            );

            return true;
        }

        ServerPlayer player = findOnlinePlayerByUUID(
                server,
                request.minecraftUUID
        );

        if (player == null) {
            notifyModerator(
                    server,
                    request,
                    "Linking failed because the Minecraft player is offline."
            );

            return false;
        }

        if (CPJailMod.getLinkedDiscordId(player.getUUID()) != null) {
            notifyModerator(
                    server,
                    request,
                    "Linking failed because the Minecraft account is already linked."
            );

            return false;
        }

        CPJailMod.link(request.discordId, player);

        player.sendSystemMessage(
                Component.literal(
                        "Your Discord account has been successfully linked!"
                )
        );

        notifyModerator(
                server,
                request,
                "Discord linking approved for " + request.minecraftUsername + "."
        );

        return true;
    }

    // --------------------------------------------------
    // REMINDERS
    // --------------------------------------------------

    private static void tick(MinecraftServer server) {
        ticks++;

        if (ticks % REMINDER_INTERVAL != 0) {
            return;
        }

        for (ServerPlayer player :
                server.getPlayerList().getPlayers()) {

            if (CPJailMod.getLinkedDiscordId(player.getUUID()) == null) {

                player.sendSystemMessage(
                        Component.literal(
                                "Reminder: Your Discord account is not linked. "
                                        + "Use /linkdiscord to link your account."
                        )
                );
            }
        }

        REQUESTS.values().removeIf(
                ManualDiscordManager::isExpired
        );
    }

    // --------------------------------------------------
    // HELPERS
    // --------------------------------------------------

    private static boolean hasPendingRequest(
            UUID playerUUID,
            String discordId
    ) {
        for (LinkRequest request : REQUESTS.values()) {
            if (request.minecraftUUID.equals(playerUUID.toString())
                    || request.discordId.equals(discordId)) {
                return true;
            }
        }

        return false;
    }

    private static boolean isValidDiscordId(String discordId) {
        return discordId != null
                && discordId.matches("[0-9]{17,20}");
    }

    private static boolean isExpired(LinkRequest request) {
        return System.currentTimeMillis() >= request.expiresAt;
    }

    private static ServerPlayer findOnlinePlayer(
            MinecraftServer server,
            String username
    ) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.getName().getString().equalsIgnoreCase(username)) {
                return player;
            }
        }

        return null;
    }

    private static ServerPlayer findOnlinePlayerByUUID(
            MinecraftServer server,
            String uuid
    ) {
        try {
            return server.getPlayerList().getPlayer(
                    UUID.fromString(uuid)
            );
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static void notifyModerator(
            MinecraftServer server,
            LinkRequest request,
            String message
    ) {
        ServerPlayer moderator = findOnlinePlayer(
                server,
                request.requestedBy
        );

        if (moderator != null) {
            moderator.sendSystemMessage(
                    Component.literal("[Manual Discord] " + message)
            );
        }

        server.getPlayerList().getPlayers().forEach(player -> {
           if (player.createCommandSourceStack()
        .permissions()
        .hasPermission(Permissions.COMMANDS_MODERATOR)
        && player != moderator) {
                player.sendSystemMessage(
                        Component.literal("[Manual Discord] " + message)
                );
            }
        });
    }

    private static int success(
            net.minecraft.commands.CommandSourceStack source,
            String message
    ) {
        source.sendSuccess(
                () -> Component.literal(message),
                true
        );

        return 1;
    }

    private static int fail(
            net.minecraft.commands.CommandSourceStack source,
            String message
    ) {
        source.sendFailure(Component.literal(message));
        return 0;
    }
}