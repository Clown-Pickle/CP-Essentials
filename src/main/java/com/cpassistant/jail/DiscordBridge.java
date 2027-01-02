
package com.cpassistant.jail;

import com.cpassistant.essentials.ManualDiscordManager;
import com.cpassistant.integration.BanHammerIntegration;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.query.QueryOptions;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import java.security.MessageDigest;
import java.security.SecureRandom;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class DiscordBridge {

    private static final int PORT = 8765;

    private static HttpServer http;
    private static MinecraftServer minecraft;
    private static ExecutorService executor;

    private static final SecureRandom RANDOM = new SecureRandom();

    private static String secret;

    private static final Map<String, Pending> pending = new HashMap<>();

    private record Pending(String discordId, long expires) {}

    private DiscordBridge() {
    }

    // =====================================
    // START
    // =====================================

    public static void start(MinecraftServer server) {

        minecraft = server;

        try {
            Path tokenFile = FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve("cpjail-bridge-token.txt");

            Files.createDirectories(tokenFile.getParent());

            if (!Files.exists(tokenFile)) {
                String generated =
                        UUID.randomUUID().toString()
                                + UUID.randomUUID();

                Files.writeString(tokenFile, generated);
            }

            secret = Files.readString(tokenFile).trim();

            http = HttpServer.create(
                    new InetSocketAddress("127.0.0.1", PORT),
                    0
            );

            http.createContext("/api", DiscordBridge::handle);

            executor = Executors.newFixedThreadPool(2);
            http.setExecutor(executor);

            http.start();

            System.out.println(
                    "[CP Essentials] Discord bridge started on 127.0.0.1:" + PORT
            );

        } catch (Exception exception) {
            System.err.println(
                    "[CP Essentials] Discord bridge failed: " + exception
            );
        }
    }

    // =====================================
    // STOP
    // =====================================

    public static void stop() {

        if (http != null) {
            http.stop(0);
            http = null;
        }

        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }

        pending.clear();
        minecraft = null;
    }

    // =====================================
    // NORMAL LINK CODE REDEMPTION
    // =====================================

    public static String redeem(String code, ServerPlayer player) {

        Pending request = pending.remove(code);

        if (request == null) {
            return "Invalid verification code.";
        }

        if (System.currentTimeMillis() > request.expires()) {
            return "Verification code expired.";
        }

        CPJailMod.link(request.discordId(), player);

        return "Discord account linked successfully!";
    }

    // =====================================
    // HTTP REQUEST HANDLER
    // =====================================

    private static void handle(HttpExchange exchange) {

        try {
            if (!exchange.getRequestMethod().equals("POST")) {
                respond(exchange, 405, error("POST required"));
                return;
            }

            String supplied = exchange.getRequestHeaders()
                    .getFirst("X-CPJail-Key");

            if (supplied == null
                    || secret == null
                    || !MessageDigest.isEqual(
                            supplied.getBytes(StandardCharsets.UTF_8),
                            secret.getBytes(StandardCharsets.UTF_8)
                    )) {

                respond(exchange, 401, error("Unauthorized"));
                return;
            }

            byte[] requestBytes = exchange.getRequestBody().readNBytes(8193);

            if (requestBytes.length > 8192) {
                respond(exchange, 413, error("Request too large"));
                return;
            }

            JsonObject request = JsonParser.parseString(
                    new String(requestBytes, StandardCharsets.UTF_8)
            ).getAsJsonObject();

            CompletableFuture<JsonObject> result = new CompletableFuture<>();

            MinecraftServer server = minecraft;

            if (server == null) {
                respond(exchange, 503, error("Minecraft server is not ready."));
                return;
            }

            server.execute(() -> {
                try {
                    result.complete(process(request));
                } catch (Exception exception) {
                    System.err.println(
                            "[CP Essentials] Discord API error: " + exception
                    );

                    result.complete(error("Minecraft operation failed."));
                }
            });

            respond(exchange, 200, result.get(5, TimeUnit.SECONDS));

        } catch (Exception exception) {
            try {
                respond(exchange, 500, error("Bridge error."));
            } catch (Exception ignored) {
            }
        }
    }

    // =====================================
    // LUCKPERMS STAFF CHECK
    // =====================================

    private static boolean isMinecraftStaff(UUID uuid) {

        try {
            LuckPerms api = LuckPermsProvider.get();

            User user = api.getUserManager().getUser(uuid);

            if (user == null) {
                return false;
            }

            return user.getInheritedGroups(QueryOptions.nonContextual())
                    .stream()
                    .anyMatch(group ->
                            group.getName().equalsIgnoreCase("owner")
                                    || group.getName().equalsIgnoreCase("admin")
                    );

        } catch (Exception exception) {
            System.err.println(
                    "[CP Essentials] LuckPerms check failed: " + exception
            );

            return false;
        }
    }

    // =====================================
    // API COMMAND PROCESSOR
    // =====================================

    private static JsonObject process(JsonObject request) {

        String action = string(request, "action");
        String discordId = string(request, "discordId");

        // ---------------------------------
        // BANHAMMER POLLING
        // ---------------------------------

        if (action.equals("banhammer_poll")) {

            JsonObject event = BanHammerIntegration.pollEvent();
            JsonObject result = success();

            if (event == null) {
                result.addProperty("hasEvent", false);
            } else {
                result.addProperty("hasEvent", true);
                result.add("event", event);
            }

            return result;
        }

        // ---------------------------------
        // CREATE NORMAL LINK CODE
        // ---------------------------------

        if (action.equals("link")) {

            if (!discordId.matches("[0-9]{15,22}")) {
                return error("Invalid Discord ID.");
            }

            pending.entrySet().removeIf(
                    entry -> entry.getValue().discordId().equals(discordId)
            );

            String code;

            do {
                code = String.valueOf(
                        10000000 + RANDOM.nextInt(90000000)
                );
            } while (pending.containsKey(code));

            pending.put(
                    code,
                    new Pending(
                            discordId,
                            System.currentTimeMillis() + 300000
                    )
            );

            JsonObject result = success();
            result.addProperty("code", code);
            result.addProperty("expiresIn", 300);

            return result;
        }

        // ---------------------------------
        // NORMAL UNLINK
        // ---------------------------------

        if (action.equals("unlink")) {

            boolean removed = CPJailMod.unlinkDiscord(discordId);

            if (!removed) {
                return error("Discord account is not linked.");
            }

            return success();
        }

        // ---------------------------------
        // MANUAL DISCORD LINKING
        // ---------------------------------

        if (action.equals("manualdiscord_poll")
                || action.equals("manualdiscord_decision")) {

            String staffDiscordId = string(request, "staffDiscordId");

            UUID staffUUID = CPJailMod.getLinkedUUID(staffDiscordId);

            if (staffUUID == null || !isMinecraftStaff(staffUUID)) {
                return error("Minecraft staff permission denied.");
            }

            // Retrieve a pending request.

            if (action.equals("manualdiscord_poll")) {

                ManualDiscordManager.LinkRequest linkRequest =
                        ManualDiscordManager.pollRequest();

                JsonObject result = success();

                if (linkRequest == null) {
                    result.addProperty("hasRequest", false);
                    return result;
                }

                result.addProperty("hasRequest", true);
                result.addProperty("requestId", linkRequest.requestId);
                result.addProperty("discordId", linkRequest.discordId);
                result.addProperty("minecraftUUID", linkRequest.minecraftUUID);
                result.addProperty("minecraftUsername", linkRequest.minecraftUsername);
                result.addProperty("requestedBy", linkRequest.requestedBy);
                result.addProperty("expiresAt", linkRequest.expiresAt);

                return result;
            }

            // Process approval or decline.

            String requestId = string(request, "requestId");

            if (requestId.isBlank()
                    || !request.has("approved")
                    || !request.get("approved").isJsonPrimitive()
                    || !request.get("approved").getAsJsonPrimitive().isBoolean()) {

                return error("Missing or invalid decision.");
            }

            boolean approved = request.get("approved").getAsBoolean();

            boolean completed = ManualDiscordManager.decideRequest(
                    minecraft,
                    requestId,
                    approved
            );

            if (!completed) {
                return error(
                        "Request expired, already handled, or could not be completed."
                );
            }

            JsonObject result = success();
            result.addProperty("approved", approved);

            return result;
        }

        // ---------------------------------
        // RESOLVE LINKED MINECRAFT ACCOUNT
        // ---------------------------------

        UUID uuid = CPJailMod.getLinkedUUID(discordId);

        if (uuid == null) {
            return error("Discord account is not linked.");
        }

        // ---------------------------------
        // STAFF CHECK
        // ---------------------------------

        if (action.equals("staffcheck")) {

            JsonObject result = success();
            result.addProperty("staff", isMinecraftStaff(uuid));

            return result;
        }

        // ---------------------------------
        // MINECRAFT PROFILE
        // ---------------------------------

        if (action.equals("profile")) {

            JsonObject result = success();

            result.addProperty("minecraftUUID", uuid.toString());
            result.addProperty("username", CPJailMod.getLinkedName(uuid));

            return result;
        }

        // ---------------------------------
        // JAIL TIME
        // ---------------------------------

        if (action.equals("jailtime")) {

            CPJailMod.Sentence sentence = CPJailMod.getSentence(uuid);

            JsonObject result = success();

            long remaining = CPJailMod.remainingSeconds(uuid);

            result.addProperty(
                    "jailed",
                    sentence != null && remaining > 0
            );

            result.addProperty("remainingSeconds", remaining);

            if (sentence != null) {
                result.addProperty("releaseTime", sentence.releaseTime);
            }

            return result;
        }

        // ---------------------------------
        // VERIFY STAFF FOR ADMIN ACTIONS
        // ---------------------------------

        boolean administrativeAction =
                action.equals("jail")
                        || action.equals("addjail")
                        || action.equals("unjail");

        if (!administrativeAction) {
            return error("Unknown action.");
        }

        String staffDiscordId = string(request, "staffDiscordId");

        UUID staffUUID = CPJailMod.getLinkedUUID(staffDiscordId);

        if (staffUUID == null || !isMinecraftStaff(staffUUID)) {
            return error("Minecraft staff permission denied.");
        }

        // ---------------------------------
        // FIND TARGET PLAYER
        // ---------------------------------

        ServerPlayer player = minecraft.getPlayerList().getPlayer(uuid);

        if (player == null) {
            return error("Player must be online.");
        }

        // ---------------------------------
        // JAIL / ADD JAIL TIME
        // ---------------------------------

        if (action.equals("jail") || action.equals("addjail")) {

            if (!request.has("minutes")
                    || !request.get("minutes").isJsonPrimitive()
                    || !request.get("minutes").getAsJsonPrimitive().isNumber()) {

                return error("Missing or invalid minutes.");
            }

            int minutes;

            try {
                minutes = request.get("minutes").getAsInt();
            } catch (Exception exception) {
                return error("Invalid minutes.");
            }

            if (minutes < 1 || minutes > 525600) {
                return error("Invalid minutes.");
            }

            String message = CPJailMod.jail(
                    player,
                    minutes,
                    action.equals("addjail"),
                    minecraft
            );

            JsonObject result = success();
            result.addProperty("message", message);

            return result;
        }

        // ---------------------------------
        // UNJAIL
        // ---------------------------------

        if (action.equals("unjail")) {

            if (CPJailMod.getSentence(uuid) == null) {
                return error("Player is not jailed.");
            }

            CPJailMod.release(player, minecraft);

            return success();
        }

        return error("Unknown action.");
    }

    // =====================================
    // JSON STRING HELPER
    // =====================================

    private static String string(JsonObject object, String key) {

        if (!object.has(key) || object.get(key).isJsonNull()) {
            return "";
        }

        try {
            return object.get(key).getAsString();
        } catch (Exception exception) {
            return "";
        }
    }

    // =====================================
    // SUCCESS RESPONSE
    // =====================================

    private static JsonObject success() {

        JsonObject json = new JsonObject();
        json.addProperty("ok", true);

        return json;
    }

    // =====================================
    // ERROR RESPONSE
    // =====================================

    private static JsonObject error(String message) {

        JsonObject json = new JsonObject();

        json.addProperty("ok", false);
        json.addProperty("error", message);

        return json;
    }

    // =====================================
    // SEND HTTP RESPONSE
    // =====================================

    private static void respond(
            HttpExchange exchange,
            int status,
            JsonObject json
    ) throws Exception {

        byte[] bytes = json.toString()
                .getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=utf-8"
        );

        exchange.sendResponseHeaders(status, bytes.length);

        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}