package com.cpassistant.jail;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.Level;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CPJailMod implements ModInitializer {

    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().create();

    private static final Path FILE =
            FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve("cpjail-data.json");

    private static Store data = new Store();

    private int ticks = 0;

    // =====================================
    // STORAGE
    // =====================================

    public static class Store {

        public boolean jailSet = false;

        public double jailX;
         public double jailY;
        public double jailZ;

        public Map<String, Sentence> prisoners =
                new HashMap<>();

        public Map<String, String> discordLinks =
                new HashMap<>();

        public Map<String, String> usernames =
                new HashMap<>();
    }

    public static class Sentence {

        public String username;
        public long releaseTime;

        public double previousX;
        public double previousY;
        public double previousZ;
    }

    // =====================================
    // INITIALIZATION
    // =====================================

    @Override
    public void onInitialize() {

        load();

        registerCommands();

        ServerTickEvents.END_SERVER_TICK.register(
                this::tick
        );

        ServerLifecycleEvents.SERVER_STARTED.register(
                DiscordBridge::start
        );

        ServerLifecycleEvents.SERVER_STOPPING.register(
                server -> DiscordBridge.stop()
        );

        System.out.println("[CP Jail] Initialized");
    }

    // =====================================
    // PLAYER LOOKUP
    // =====================================

    private static ServerPlayer findOnlinePlayer(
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
    // COMMAND REGISTRATION
    // =====================================

    public static String getLinkedDiscordId(UUID minecraftUUID) {

    String target = minecraftUUID.toString();

    for (Map.Entry<String, String> entry :
            data.discordLinks.entrySet()) {

        if (target.equals(entry.getValue())) {
            return entry.getKey();
        }
    }

    return null;
}
    private void registerCommands() {

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {

                    // /cpjail

                    dispatcher.register(
                            Commands.literal("cpjail")
                                    .executes(ctx -> {

                                        ctx.getSource().sendSuccess(
                                                () -> Component.literal(
                                                        "CP Jail System is running!"
                                                ),
                                                false
                                        );

                                        return 1;
                                    })
                    );

                    // /setjail

                    dispatcher.register(
 Commands.literal("setjail")
                                    .requires(source ->
                                            source.permissions().hasPermission(
                                                    Permissions.COMMANDS_MODERATOR
                                            )
                                    )
                                    .executes(ctx -> {

                                        ServerPlayer player =
                                                ctx.getSource()
                                                        .getPlayerOrException();

                                        if (!player.level()
                                                .dimension()
                                                .equals(Level.OVERWORLD)) {

                                            ctx.getSource().sendFailure(
                                                    Component.literal(
                                                            "Set jail in the Overworld."
                                                    )
                                            );

                                            return 0;
                                        }

                                        data.jailX = player.getX();
                                        data.jailY = player.getY();
                                        data.jailZ = player.getZ();

                                        data.jailSet = true;

                                        save();

                                        ctx.getSource().sendSuccess(
                                                () -> Component.literal(
                                                        "Jail location saved!"
                                                ),
                                                false
                                        );

                                        return 1;
                                    })
                    );

                    // /jail

                    dispatcher.register(
                            Commands.literal("jail")
                                    .requires(source ->
                                            source.permissions().hasPermission(
                                                 Permissions.COMMANDS_MODERATOR
                                            )
                                    )
                                    .then(
                                            Commands.argument(
                                                    "player",
                                                    StringArgumentType.word()
                                            ).then(
                                                    Commands.argument(
                                                            "minutes",
                                                            IntegerArgumentType.integer(
                                                                    1, 525600
                                                            )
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
                                                            ctx.getSource().sendFailure(
                                                                    Component.literal(
                                                                            "Player is not online: " + username
                                                                    )
                                                            );
                                                            return 0;
                                                        }

                                                        int minutes =
                                                                IntegerArgumentType.getInteger(
                                                                        ctx, "minutes"
                                                                );

                                                        String result = jail(
                                                                target,
                                                                minutes,
                                                                false,
                                                                ctx.getSource().getServer()
                                                        );

                                                        ctx.getSource().sendSuccess(
                                                                () -> Component.literal(result),
                                                                true
                                                         );

                                                        return 1;
                                                    })
                                            )
                                    )
                    );

                    // /addjail

                    dispatcher.register(
                            Commands.literal("addjail")
                                    .requires(source ->
                                            source.permissions().hasPermission(
                                                    Permissions.COMMANDS_MODERATOR
                                            )
                                    )
                                    .then(
                                            Commands.argument(
                                                    "player",
                                                    StringArgumentType.word()
                                            ).then(
                                                    Commands.argument(
                                                            "minutes",
                                                            IntegerArgumentType.integer(
                                                                    1, 525600
                                                            )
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
                                                            ctx.getSource().sendFailure(
                                                                    Component.literal(
                                                                            "Player is not online: " + username
                                                                    )
                                                            );
                                                            return 0;
                                                        }

                                                        int minutes =
                                                        IntegerArgumentType.getInteger(
                                                                        ctx, "minutes"
                                                                );

                                                        String result = jail(
                                                                target,
                                                                minutes,
                                                                true,
                                                                ctx.getSource().getServer()
                                                        );

                                                        ctx.getSource().sendSuccess(
                                                                () -> Component.literal(result),
                                                                true
                                                        );

                                                        return 1;
                                                    })
                                            )
                                    )
                    );

                    // /unjail

                    dispatcher.register(
                            Commands.literal("unjail")
                                    .requires(source ->
                                            source.permissions().hasPermission(
                                                    Permissions.COMMANDS_MODERATOR
                                            )
                                    )
                                    .then(
                                            Commands.argument(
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
                                                    ctx.getSource().sendFailure(
                                                         Component.literal(
                                                                    "Player is not online: " + username
                                                            )
                                                    );
                                                    return 0;
                                                }

                                                if (getSentence(
                                                        target.getUUID()
                                                ) == null) {

                                                    ctx.getSource().sendFailure(
                                                            Component.literal(
                                                                    "Player is not jailed."
                                                            )
                                                    );

                                                    return 0;
                                                }

                                                release(
                                                        target,
                                                        ctx.getSource().getServer()
                                                );

                                                return 1;
                                            })
                                    )
                    );

                    // /jailtime

                    dispatcher.register(
                            Commands.literal("jailtime")
                                    .executes(ctx -> {

                                        ServerPlayer player =
                                                ctx.getSource()
                                                        .getPlayerOrException();

                                        long remaining =
                                                remainingSeconds(
                                                        player.getUUID()
                                                );

                                        ctx.getSource().sendSuccess(
                                                () -> Component.literal(
                                                        formatTime(remaining)
                                                ),
                                                false
                                                                                        );

                                        return 1;
                                    })
                    );

                    // /linkdiscord

                    dispatcher.register(
                            Commands.literal("linkdiscord")
                                    .then(
                                            Commands.argument(
                                                    "code",
                                                    StringArgumentType.word()
                                            ).executes(ctx -> {

                                                ServerPlayer player =
                                                        ctx.getSource()
                                                                .getPlayerOrException();

                                                String code =
                                                        StringArgumentType.getString(
                                                                ctx, "code"
                                                        );

                                                String result =
                                                        DiscordBridge.redeem(
                                                                code, player
                                                        );

                                                ctx.getSource().sendSuccess(
                                                        () -> Component.literal(result),
                                                        false
                                                );

                                                return 1;
                                            })
                                    )
                    );

                    // /unlinkdiscord

                    dispatcher.register(
                            Commands.literal("unlinkdiscord")
                                    .executes(ctx -> {

                                        ServerPlayer player =
                                                ctx.getSource()
                                                        .getPlayerOrException();

String uuid =
                                                player.getUUID().toString();

                                        boolean removed =
                                                data.discordLinks.entrySet()
                                                        .removeIf(entry ->
                                                                entry.getValue().equals(uuid)
                                                        );

                                        if (removed) {
                                            save();
                                        }

                                        ctx.getSource().sendSuccess(
                                                () -> Component.literal(
                                                        removed
                                                                ? "Discord account unlinked."
                                                                : "No Discord account linked."
                                                ),
                                                false
                                        );

                                        return 1;
                                    })
                    );
                }
        );
    }
public static boolean unlinkDiscord(String discordId) {

    if (!data.discordLinks.containsKey(discordId)) {
        return false;
    }

    data.discordLinks.remove(discordId);

    save();

    return true;
}
    // =====================================
    // JAIL MANAGEMENT
    // =====================================

    public static String jail(
            ServerPlayer player,
            int minutes,
            boolean extend,
            MinecraftServer server
    ) {

        if (minutes < 1 || minutes > 525600) {
            return "Invalid sentence duration.";
        }

        if (!data.jailSet) {
            return "Use /setjail first.";
        }

        Sentence existing =
                getSentence(player.getUUID());

        if (extend) {

            if (existing == null) {
                return "Player is not jailed.";
            }

            existing.releaseTime =
                    Math.max(
                            existing.releaseTime,
                            System.currentTimeMillis()
                    ) + minutes * 60000L;

            save();

            return "Added " + minutes + " minutes.";
        }

        if (existing != null) {
            return "Player is already jailed.";
        }

        if (!player.level().dimension()
                .equals(Level.OVERWORLD)) {

            return "Player must be in the Overworld.";
        }

        Sentence sentence = new Sentence();

        sentence.username =
                player.getName().getString();

        sentence.releaseTime =
                System.currentTimeMillis()
                        + minutes * 60000L;

        sentence.previousX = player.getX();
        sentence.previousY = player.getY();
        sentence.previousZ = player.getZ();

        data.prisoners.put(
                player.getUUID().toString(),
                sentence
        );

        save();

        sendToJail(player, server);

 player.sendSystemMessage(
                Component.literal(
                        "You have been jailed for "
                                + minutes + " minutes."
                )
        );

        return "Player jailed successfully.";
    }

    public static Sentence getSentence(UUID uuid) {

        return data.prisoners.get(
                uuid.toString()
        );
    }

    public static long remainingSeconds(UUID uuid) {

        Sentence sentence = getSentence(uuid);

        if (sentence == null) {
            return 0;
        }
 return Math.max(
                0,
                (sentence.releaseTime
                        - System.currentTimeMillis() + 999) / 1000
        );
    }

    public static String formatTime(long seconds) {

        return "Remaining jail time: "
                + (seconds / 3600) + "h "
                + ((seconds % 3600) / 60) + "m "
                + (seconds % 60) + "s";
    }

    // =====================================
    // TELEPORT TO JAIL
    // =====================================

    private static void sendToJail(
            ServerPlayer player,
            MinecraftServer server
    ) {

        player.teleportTo(
             server.overworld(),
                data.jailX,
                data.jailY,
                data.jailZ,
                java.util.Set.of(),
                player.getYRot(),
                player.getXRot(),
                false
        );
    }

    // =====================================
    // RELEASE PLAYER
    // =====================================

    public static void release(
            ServerPlayer player,
            MinecraftServer server
    ) {

        Sentence sentence =
                getSentence(player.getUUID());

        if (sentence == null) {
            return;
        }

        player.teleportTo(
                server.overworld(),
                sentence.previousX,
                sentence.previousY,
                sentence.previousZ,
                java.util.Set.of(),
                player.getYRot(),
                player.getXRot(),
                false
        );

        data.prisoners.remove(
                player.getUUID().toString()
        );

        save();

        player.sendSystemMessage(
                Component.literal(
                        "You have been released from jail!"
                )
        );
    }

    // =====================================
    // AUTOMATIC JAIL CHECK
    // =====================================

    private void tick(MinecraftServer server) {

        if (++ticks < 20) {
            return;
        }

        ticks = 0;

        for (ServerPlayer player :
                server.getPlayerList().getPlayers()) {

            Sentence sentence =
                    getSentence(player.getUUID());

            if (sentence == null) {
                continue;
            }

            if (remainingSeconds(player.getUUID()) == 0) {

                release(player, server);
                continue;
            }

            double dx = player.getX() - data.jailX;
            double dy = player.getY() - data.jailY;
            double dz = player.getZ() - data.jailZ;

            if (!player.level().dimension().equals(Level.OVERWORLD)
                    || dx * dx + dy * dy + dz * dz > 25) {

                sendToJail(player, server);
            }
        }
    }

    // =====================================
    // DISCORD ACCOUNT LINKING
    // =====================================

    public static void link(
            String discordId,
            ServerPlayer player
    ) {

        String uuid = player.getUUID().toString();

        data.discordLinks.entrySet().removeIf(
                entry -> entry.getValue().equals(uuid)
        );

        data.discordLinks.put(discordId, uuid);

        data.usernames.put(
                uuid,
                player.getName().getString()
        );

        save();
    }
 public static UUID getLinkedUUID(String discordId) {

        String value =
                data.discordLinks.get(discordId);

        if (value == null) {
            return null;
        }

        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static String getLinkedName(UUID uuid) {

        return data.usernames.getOrDefault(
                uuid.toString(),
                "Unknown"
        );
    }

    // =====================================
    // SAVE DATA
    // =====================================

    public static void save() {

        try {
                        Files.createDirectories(
                    FILE.getParent()
            );

            Path temporary =
                    FILE.resolveSibling(
                            FILE.getFileName() + ".tmp"
                    );

            Files.writeString(
                    temporary,
                    GSON.toJson(data)
            );

            Files.move(
                    temporary,
                    FILE,
                    StandardCopyOption.REPLACE_EXISTING
            );

        } catch (Exception e) {

            System.err.println(
                    "[CP Jail] Save error: " + e
            );
        }
    }

    // =====================================
    // LOAD DATA
    // =====================================

    private static void load() {

        if (!Files.exists(FILE)) {
            return;
        }

        try {

            Store loaded = GSON.fromJson(
                    Files.readString(FILE),
                    Store.class
            );

            if (loaded != null) {
                data = loaded;
            }

            if (data.prisoners == null) {
                data.prisoners = new HashMap<>();
            }
            if (data.discordLinks == null) {
                data.discordLinks = new HashMap<>();
            }

            if (data.usernames == null) {
                data.usernames = new HashMap<>();
            }

        } catch (Exception e) {

            System.err.println(
                    "[CP Jail] Load error: " + e
            );
        }
    }
}