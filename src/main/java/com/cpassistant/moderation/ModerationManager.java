
package com.cpassistant.moderation;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ModerationManager {

    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().create();

    private static final Path FILE =
            FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve("cpessentials-moderation.json");

    private static Store data = new Store();

    private static boolean initialized = false;

    private ModerationManager() {
    }

    // --------------------------------------------------
    // DATA STORAGE
    // --------------------------------------------------

    public static class Store {
        public Map<String, Punishment> bans = new HashMap<>();
        public Map<String, Punishment> mutes = new HashMap<>();
        public Map<String, List<Punishment>> warnings = new HashMap<>();
        public List<Punishment> history = new ArrayList<>();
    }

    public static class Punishment {
        public String uuid;
        public String username;
        public String action;
        public String reason;
        public String moderator;

        public long createdAt;
        public long expiresAt;

        public boolean active = true;

        public String removedBy;
        public String removalReason;
        public long removedAt;
    }

    // --------------------------------------------------
    // INITIALIZATION
    // --------------------------------------------------

    public static void initialize() {
        if (initialized) {
            return;
        }

        initialized = true;

        load();
        registerCommands();

        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register(
                (message, sender, boundChatType) -> {
                    Punishment mute = getActive(data.mutes, sender.getUUID());

                    if (mute == null) {
                        return true;
                    }

                    sender.sendSystemMessage(
                            Component.literal(
                                    "You are muted. Reason: " + mute.reason
                            )
                    );

                    if (mute.expiresAt > 0) {
                        sender.sendSystemMessage(
                                Component.literal(
                                        "Time remaining: "
                                                + formatDuration(
                                                        mute.expiresAt - System.currentTimeMillis()
                                                )
                                )
                        );
                    }

                    return false;
                }
        );

        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> {
                    ServerPlayer player = handler.player;

                    Punishment ban = getActive(data.bans, player.getUUID());

                    if (ban != null) {
                        String message =
                                "You are banned from this server.\n"
                                        + "Reason: " + ban.reason;

                        if (ban.expiresAt > 0) {
                            message += "\nExpires in: "
                                    + formatDuration(
                                            ban.expiresAt - System.currentTimeMillis()
                                    );
                        } else {
                            message += "\nThis ban is permanent.";
                        }

                        player.connection.disconnect(
                                Component.literal(message)
                        );
                    }
                }
        );

        ServerTickEvents.END_SERVER_TICK.register(
                ModerationManager::tick
        );

        System.out.println("[CP Essentials] Moderation initialized.");
    }

    // --------------------------------------------------
    // COMMAND REGISTRATION
    // --------------------------------------------------

    private static void registerCommands() {

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {

                    // /ban <player> <reason>

                    dispatcher.register(
                            Commands.literal("ban")
                                    .requires(ModerationManager::isModerator)
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "reason",
                                            StringArgumentType.greedyString()
                                    ).executes(ctx -> {
                                        String username =
                                                StringArgumentType.getString(ctx, "player");

                                        String reason =
                                                StringArgumentType.getString(ctx, "reason");

                                        ServerPlayer target = findOnlinePlayer(
                                                ctx.getSource().getServer(),
                                                username
                                        );

                                        if (target == null) {
                                            return fail(ctx.getSource(),
                                                    "Player must be online for this command.");
                                        }

                                        recordPunishment(
                                                target,
                                                "BAN",
                                                reason,
                                                getModeratorName(ctx.getSource().getPlayer()),
                                                0
                                        );

                                        target.connection.disconnect(
                                                Component.literal(
                                                        "You have been permanently banned.\nReason: "
                                                                + reason
                                                )
                                        );

                                        return success(ctx.getSource(),
                                                "Banned " + username + ". Reason: " + reason);
                                    })))
                    );

                    // /tempban <player> <duration> <reason>

                    dispatcher.register(
                            Commands.literal("tempban")
                                    .requires(ModerationManager::isModerator)
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "duration",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "reason",
                                            StringArgumentType.greedyString()
                                    ).executes(ctx -> {
                                        String username =
                                                StringArgumentType.getString(ctx, "player");

                                        String duration =
                                                StringArgumentType.getString(ctx, "duration");

                                        String reason =
                                                StringArgumentType.getString(ctx, "reason");

                                        long milliseconds = parseDuration(duration);

                                        if (milliseconds <= 0) {
                                            return fail(ctx.getSource(),
                                                    "Invalid duration. Examples: 30m, 2h, 7d, 1w.");
                                        }

                                        ServerPlayer target = findOnlinePlayer(
                                                ctx.getSource().getServer(),
                                                username
                                        );

                                        if (target == null) {
                                            return fail(ctx.getSource(),
                                                    "Player must be online for this command.");
                                        }

                                        recordPunishment(
                                                target,
                                                "TEMPBAN",
                                                reason,
                                                getModeratorName(ctx.getSource().getPlayer()),
                                                System.currentTimeMillis() + milliseconds
                                        );

                                        target.connection.disconnect(
                                                Component.literal(
                                                        "You have been temporarily banned.\n"
                                                                + "Reason: " + reason
                                                                + "\nDuration: " + duration
                                                )
                                        );

                                        return success(ctx.getSource(),
                                                "Temporarily banned " + username
                                                        + " for " + duration
                                                        + ". Reason: " + reason);
                                    }))))
                    );

                    // /unban <player> <reason>

                    dispatcher.register(
                            Commands.literal("unban")
                                    .requires(ModerationManager::isModerator)
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "reason",
                                            StringArgumentType.greedyString()
                                    ).executes(ctx -> {
                                        String username =
                                                StringArgumentType.getString(ctx, "player");

                                        String reason =
                                                StringArgumentType.getString(ctx, "reason");

                                        Punishment ban = findByUsername(data.bans, username);

                                        if (ban == null || !ban.active) {
                                            return fail(ctx.getSource(),
                                                    "That player does not have an active ban.");
                                        }

                                        removePunishment(
                                                ban,
                                                getModeratorName(ctx.getSource().getPlayer()),
                                                reason
                                        );

                                        save();

                                        return success(ctx.getSource(),
                                                "Unbanned " + username
                                                        + ". Reason: " + reason);
                                    })))
                    );

                    // /baninfo <player>

                    dispatcher.register(
                            Commands.literal("baninfo")
                                    .requires(ModerationManager::isModerator)
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).executes(ctx -> {
                                        String username =
                                                StringArgumentType.getString(ctx, "player");

                                        Punishment ban = findByUsername(data.bans, username);

                                        if (ban == null || !ban.active) {
                                            return fail(ctx.getSource(),
                                                    "No active ban found for " + username + ".");
                                        }

                                        sendPunishmentInfo(ctx.getSource(), ban);
                                        return 1;
                                    }))
                    );

                    // /banlist

                    dispatcher.register(
                            Commands.literal("banlist")
                                    .requires(ModerationManager::isModerator)
                                    .executes(ctx -> {
                                        int count = 0;

                                        ctx.getSource().sendSuccess(
                                                () -> Component.literal("Active bans:"),
                                                false
                                        );

                                        for (Punishment ban : data.bans.values()) {
                                            if (!isExpired(ban)) {
                                                count++;

                                                ctx.getSource().sendSuccess(
                                                        () -> Component.literal(
                                                                "- " + ban.username
                                                                        + " | " + ban.reason
                                                        ),
                                                        false
                                                );
                                            }
                                        }

                                        final int total = count;

                                        ctx.getSource().sendSuccess(
                                                () -> Component.literal(
                                                        "Total active bans: " + total
                                                ),
                                                false
                                        );

                                        return 1;
                                    })
                    );

                    // /warn <player> <reason>

                    dispatcher.register(
                            Commands.literal("warn")
                                    .requires(ModerationManager::isModerator)
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "reason",
                                            StringArgumentType.greedyString()
                                    ).executes(ctx -> {
                                        return issueWarning(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "reason"),
                                                0
                                        );
                                    })))
                    );

                    // /tempwarn <player> <duration> <reason>

                    dispatcher.register(
                            Commands.literal("tempwarn")
                                    .requires(ModerationManager::isModerator)
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "duration",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "reason",
                                            StringArgumentType.greedyString()
                                    ).executes(ctx -> {
                                        long duration = parseDuration(
                                                StringArgumentType.getString(ctx, "duration")
                                        );

                                        if (duration <= 0) {
                                            return fail(ctx.getSource(),
                                                    "Invalid duration. Examples: 30m, 2h, 7d.");
                                        }

                                        return issueWarning(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "reason"),
                                                System.currentTimeMillis() + duration
                                        );
                                    }))))
                    );

                    // /warnings <player>

                    dispatcher.register(
                            Commands.literal("warnings")
                                    .requires(ModerationManager::isModerator)
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).executes(ctx -> {
                                        String username =
                                                StringArgumentType.getString(ctx, "player");

                                        String uuid = findUUIDByUsername(username);

                                        if (uuid == null) {
                                            return fail(ctx.getSource(),
                                                    "No warning history found for " + username + ".");
                                        }

                                        List<Punishment> warnings = data.warnings.get(uuid);

                                        if (warnings == null || warnings.isEmpty()) {
                                            return fail(ctx.getSource(),
                                                    "No warnings found for " + username + ".");
                                        }

                                        ctx.getSource().sendSuccess(
                                                () -> Component.literal(
                                                        "Warnings for " + username + ":"
                                                ),
                                                false
                                        );

                                        for (Punishment warning : warnings) {
                                            String status = warning.active
                                                    && !isExpired(warning)
                                                    ? "ACTIVE"
                                                    : "EXPIRED/REMOVED";

                                            ctx.getSource().sendSuccess(
                                                    () -> Component.literal(
                                                            "- [" + status + "] "
                                                                    + warning.action
                                                                    + " | " + warning.reason
                                                                    + " | By: " + warning.moderator
                                                    ),
                                                    false
                                            );
                                        }

                                        return 1;
                                    }))
                    );

                    // /clearwarnings <player> <reason>

                    dispatcher.register(
                            Commands.literal("clearwarnings")
                                    .requires(ModerationManager::isModerator)
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "reason",
                                            StringArgumentType.greedyString()
                                    ).executes(ctx -> {
                                        String username =
                                                StringArgumentType.getString(ctx, "player");

                                        String reason =
                                                StringArgumentType.getString(ctx, "reason");

                                        String uuid = findUUIDByUsername(username);

                                        if (uuid == null || !data.warnings.containsKey(uuid)) {
                                            return fail(ctx.getSource(),
                                                    "No warnings found for " + username + ".");
                                        }

                                        String moderator =
                                                getModeratorName(ctx.getSource().getPlayer());

                                        for (Punishment warning : data.warnings.get(uuid)) {
                                            if (warning.active) {
                                                removePunishment(warning, moderator, reason);
                                            }
                                        }

                                        save();

                                        recordStandalone(
                                                uuid,
                                                username,
                                                "CLEARWARNINGS",
                                                reason,
                                                moderator
                                        );

                                        return success(ctx.getSource(),
                                                "Cleared active warnings for " + username
                                                        + ". Reason: " + reason);
                                    })))
                    );

                    // /kick <player> <reason>

                    dispatcher.register(
                            Commands.literal("kick")
                                    .requires(ModerationManager::isModerator)
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "reason",
                                            StringArgumentType.greedyString()
                                    ).executes(ctx -> {
                                        String username =
                                                StringArgumentType.getString(ctx, "player");

                                        String reason =
                                                StringArgumentType.getString(ctx, "reason");

                                        ServerPlayer target = findOnlinePlayer(
                                                ctx.getSource().getServer(),
                                                username
                                        );

                                        if (target == null) {
                                            return fail(ctx.getSource(),
                                                    "Player is not online: " + username);
                                        }

                                        recordPunishment(
                                                target,
                                                "KICK",
                                                reason,
                                                getModeratorName(ctx.getSource().getPlayer()),
                                                0
                                        );

                                        target.connection.disconnect(
                                                Component.literal(
                                                        "You have been kicked.\nReason: " + reason
                                                )
                                        );

                                        return success(ctx.getSource(),
                                                "Kicked " + username + ". Reason: " + reason);
                                    })))
                    );

                    // /mute <player> <reason>

                    dispatcher.register(
                            Commands.literal("mute")
                                    .requires(ModerationManager::isModerator)
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "reason",
                                            StringArgumentType.greedyString()
                                    ).executes(ctx -> {
                                        return mutePlayer(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "reason"),
                                                0
                                        );
                                    })))
                    );

                    // /tempmute <player> <duration> <reason>

                    dispatcher.register(
                            Commands.literal("tempmute")
                                    .requires(ModerationManager::isModerator)
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "duration",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "reason",
                                            StringArgumentType.greedyString()
                                    ).executes(ctx -> {
                                        long duration = parseDuration(
                                                StringArgumentType.getString(ctx, "duration")
                                        );

                                        if (duration <= 0) {
                                            return fail(ctx.getSource(),
                                                    "Invalid duration. Examples: 30m, 2h, 7d.");
                                        }

                                        return mutePlayer(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "reason"),
                                                System.currentTimeMillis() + duration
                                        );
                                    }))))
                    );

                    // /unmute <player> <reason>

                    dispatcher.register(
                            Commands.literal("unmute")
                                    .requires(ModerationManager::isModerator)
                                    .then(Commands.argument(
                                            "player",
                                            StringArgumentType.word()
                                    ).then(Commands.argument(
                                            "reason",
                                            StringArgumentType.greedyString()
                                    ).executes(ctx -> {
                                        String username =
                                                StringArgumentType.getString(ctx, "player");

                                        String reason =
                                                StringArgumentType.getString(ctx, "reason");

                                        Punishment mute = findByUsername(data.mutes, username);

                                        if (mute == null || !mute.active) {
                                            return fail(ctx.getSource(),
                                                    "That player is not muted.");
                                        }

                                        removePunishment(
                                                mute,
                                                getModeratorName(ctx.getSource().getPlayer()),
                                                reason
                                        );

                                        save();

                                        return success(ctx.getSource(),
                                                "Unmuted " + username
                                                        + ". Reason: " + reason);
                                    })))
                    );
                }
        );
    }

    // --------------------------------------------------
    // PUNISHMENT ACTIONS
    // --------------------------------------------------

    private static int issueWarning(
            net.minecraft.commands.CommandSourceStack source,
            String username,
            String reason,
            long expiresAt
    ) {
        ServerPlayer target = findOnlinePlayer(source.getServer(), username);

        if (target == null) {
            return fail(source, "Player must be online for this command.");
        }

        String action = expiresAt > 0 ? "TEMPWARN" : "WARN";

        Punishment warning = recordPunishment(
                target,
                action,
                reason,
                getModeratorName(source.getPlayer()),
                expiresAt
        );

        target.sendSystemMessage(
                Component.literal(
                        "You have received a warning.\nReason: " + reason
                )
        );

        if (expiresAt > 0) {
            target.sendSystemMessage(
                    Component.literal(
                            "Warning expires in: "
                                    + formatDuration(expiresAt - System.currentTimeMillis())
                    )
            );
        }

        return success(source,
                "Warned " + username + ". Reason: " + warning.reason);
    }

    private static int mutePlayer(
            net.minecraft.commands.CommandSourceStack source,
            String username,
            String reason,
            long expiresAt
    ) {
        ServerPlayer target = findOnlinePlayer(source.getServer(), username);

        if (target == null) {
            return fail(source, "Player must be online for this command.");
        }

        String action = expiresAt > 0 ? "TEMPMUTE" : "MUTE";

        Punishment mute = recordPunishment(
                target,
                action,
                reason,
                getModeratorName(source.getPlayer()),
                expiresAt
        );

        data.mutes.put(target.getUUID().toString(), mute);
        save();

        target.sendSystemMessage(
                Component.literal(
                        "You have been muted.\nReason: " + reason
                )
        );

        if (expiresAt > 0) {
            target.sendSystemMessage(
                    Component.literal(
                            "Mute expires in: "
                                    + formatDuration(expiresAt - System.currentTimeMillis())
                    )
            );
        }

        return success(source,
                "Muted " + username + ". Reason: " + reason);
    }

    private static Punishment recordPunishment(
            ServerPlayer target,
            String action,
            String reason,
            String moderator,
            long expiresAt
    ) {
        Punishment punishment = new Punishment();

        punishment.uuid = target.getUUID().toString();
        punishment.username = target.getName().getString();
        punishment.action = action;
        punishment.reason = cleanReason(reason);
        punishment.moderator = moderator;
        punishment.createdAt = System.currentTimeMillis();
        punishment.expiresAt = expiresAt;

        data.history.add(punishment);

        if (action.equals("BAN") || action.equals("TEMPBAN")) {
            data.bans.put(punishment.uuid, punishment);
        }

        if (action.equals("MUTE") || action.equals("TEMPMUTE")) {
            data.mutes.put(punishment.uuid, punishment);
        }

        if (action.equals("WARN") || action.equals("TEMPWARN")) {
            data.warnings.computeIfAbsent(
                    punishment.uuid,
                    ignored -> new ArrayList<>()
            ).add(punishment);
        }

        save();
        return punishment;
    }

    private static void recordStandalone(
            String uuid,
            String username,
            String action,
            String reason,
            String moderator
    ) {
        Punishment entry = new Punishment();

        entry.uuid = uuid;
        entry.username = username;
        entry.action = action;
        entry.reason = cleanReason(reason);
        entry.moderator = moderator;
        entry.createdAt = System.currentTimeMillis();

        data.history.add(entry);
        save();
    }

    private static void removePunishment(
            Punishment punishment,
            String moderator,
            String reason
    ) {
        punishment.active = false;
        punishment.removedBy = moderator;
        punishment.removalReason = cleanReason(reason);
        punishment.removedAt = System.currentTimeMillis();

        Punishment removal = new Punishment();

        removal.uuid = punishment.uuid;
        removal.username = punishment.username;
        removal.action = "REMOVAL_" + punishment.action;
        removal.reason = cleanReason(reason);
        removal.moderator = moderator;
        removal.createdAt = System.currentTimeMillis();

        data.history.add(removal);
    }

    // --------------------------------------------------
    // EXPIRATION
    // --------------------------------------------------

    private static void tick(MinecraftServer server) {
        long now = System.currentTimeMillis();
        boolean changed = false;

        for (Punishment punishment : data.bans.values()) {
            if (punishment.active
                    && punishment.expiresAt > 0
                    && punishment.expiresAt <= now) {
                punishment.active = false;
                changed = true;
            }
        }

        for (Punishment punishment : data.mutes.values()) {
            if (punishment.active
                    && punishment.expiresAt > 0
                    && punishment.expiresAt <= now) {
                punishment.active = false;
                changed = true;
            }
        }

        for (List<Punishment> warnings : data.warnings.values()) {
            for (Punishment warning : warnings) {
                if (warning.active
                        && warning.expiresAt > 0
                        && warning.expiresAt <= now) {
                    warning.active = false;
                    changed = true;
                }
            }
        }

        if (changed) {
            save();
        }
    }

    // --------------------------------------------------
    // LOOKUPS
    // --------------------------------------------------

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

    private static Punishment findByUsername(
            Map<String, Punishment> punishments,
            String username
    ) {
        for (Punishment punishment : punishments.values()) {
            if (punishment.username.equalsIgnoreCase(username)) {
                return punishment;
            }
        }

        return null;
    }

    private static String findUUIDByUsername(String username) {
        for (Map.Entry<String, List<Punishment>> entry : data.warnings.entrySet()) {
            for (Punishment warning : entry.getValue()) {
                if (warning.username.equalsIgnoreCase(username)) {
                    return entry.getKey();
                }
            }
        }

        return null;
    }

    private static Punishment getActive(
            Map<String, Punishment> punishments,
            UUID uuid
    ) {
        Punishment punishment = punishments.get(uuid.toString());

        if (punishment == null || !punishment.active) {
            return null;
        }

        if (isExpired(punishment)) {
            punishment.active = false;
            save();
            return null;
        }

        return punishment;
    }

    private static boolean isExpired(Punishment punishment) {
        return punishment.expiresAt > 0
                && punishment.expiresAt <= System.currentTimeMillis();
    }

    // --------------------------------------------------
    // COMMAND HELPERS
    // --------------------------------------------------

    private static boolean isModerator(
            net.minecraft.commands.CommandSourceStack source
    ) {
        return source.permissions().hasPermission(
                Permissions.COMMANDS_MODERATOR
        );
    }

    private static String getModeratorName(ServerPlayer player) {
        return player == null ? "Console" : player.getName().getString();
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

    private static void sendPunishmentInfo(
            net.minecraft.commands.CommandSourceStack source,
            Punishment punishment
    ) {
        source.sendSuccess(
                () -> Component.literal("Punishment information for "
                        + punishment.username),
                false
        );

        source.sendSuccess(
                () -> Component.literal("Type: " + punishment.action),
                false
        );

        source.sendSuccess(
                () -> Component.literal("Reason: " + punishment.reason),
                false
        );

        source.sendSuccess(
                () -> Component.literal("Moderator: " + punishment.moderator),
                false
        );

        source.sendSuccess(
                () -> Component.literal("Issued: " + punishment.createdAt),
                false
        );

        source.sendSuccess(
                () -> Component.literal(
                        punishment.expiresAt == 0
                                ? "Duration: Permanent"
                                : "Expires: " + punishment.expiresAt
                ),
                false
        );
    }

    // --------------------------------------------------
    // DURATION PARSER
    // --------------------------------------------------

    private static long parseDuration(String input) {
        try {
            if (input == null || input.length() < 2) {
                return -1;
            }

            String number = input.substring(0, input.length() - 1);
            char unit = Character.toLowerCase(
                    input.charAt(input.length() - 1)
            );

            long amount = Long.parseLong(number);

            if (amount <= 0) {
                return -1;
            }

            long multiplier = switch (unit) {
                case 's' -> 1_000L;
                case 'm' -> 60_000L;
                case 'h' -> 3_600_000L;
                case 'd' -> 86_400_000L;
                case 'w' -> 604_800_000L;
                default -> -1L;
            };

            if (multiplier < 0 || amount > Long.MAX_VALUE / multiplier) {
                return -1;
            }

            return amount * multiplier;

        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    private static String formatDuration(long milliseconds) {
        if (milliseconds <= 0) {
            return "Expired";
        }

        long seconds = milliseconds / 1000;

        long days = seconds / 86400;
        seconds %= 86400;

        long hours = seconds / 3600;
        seconds %= 3600;

        long minutes = seconds / 60;
        seconds %= 60;

        return days + "d " + hours + "h " + minutes + "m " + seconds + "s";
    }

    private static String cleanReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return "No reason provided";
        }

        return reason.trim();
    }

    // --------------------------------------------------
    // SAVE / LOAD
    // --------------------------------------------------

    private static void load() {
        try {
            if (!Files.exists(FILE)) {
                data = new Store();
                save();
                return;
            }

            Store loaded = GSON.fromJson(
                    Files.readString(FILE),
                    Store.class
            );

            data = loaded == null ? new Store() : loaded;

            if (data.bans == null) {
                data.bans = new HashMap<>();
            }

            if (data.mutes == null) {
                data.mutes = new HashMap<>();
            }

            if (data.warnings == null) {
                data.warnings = new HashMap<>();
            }

            if (data.history == null) {
                data.history = new ArrayList<>();
            }

        } catch (Exception exception) {
            System.err.println(
                    "[CP Essentials] Failed to load moderation data: "
                            + exception.getMessage()
            );

            data = new Store();
        }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());

            Path temporary = FILE.resolveSibling(
                    FILE.getFileName() + ".tmp"
            );

            Files.writeString(
                    temporary,
                    GSON.toJson(data)
            );

            Files.move(
                    temporary,
                    FILE,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE
            );

        } catch (IOException exception) {
            System.err.println(
                    "[CP Essentials] Failed to save moderation data: "
                            + exception.getMessage()
            );
        }
    }
}