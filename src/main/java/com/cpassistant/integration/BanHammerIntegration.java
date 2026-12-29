package com.cpassistant.integration;

import com.google.gson.JsonObject;

import com.cpassistant.jail.CPJailMod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class BanHammerIntegration {

    private static final ConcurrentLinkedQueue<JsonObject> EVENTS =
            new ConcurrentLinkedQueue<>();

    private BanHammerIntegration() {}

    public static boolean recordPunishment(
            String minecraftUUID,
            String action,
            String reason,
            String moderator,
            String duration
    ) {

        UUID uuid;

        try {
            uuid = UUID.fromString(minecraftUUID);
        } catch (Exception exception) {
            return false;
        }

        String discordId = findDiscordAccount(uuid);

        if (discordId == null) {
            System.out.println(
                    "[CP Essentials] Punishment ignored: player has no linked Discord account."
            );
            return false;
        }

        JsonObject event = new JsonObject();

        event.addProperty("discordId", discordId);
        event.addProperty("minecraftUUID", uuid.toString());
        event.addProperty("minecraftUsername",
                CPJailMod.getLinkedName(uuid));
        event.addProperty("action", action);
        event.addProperty("reason",
                reason == null || reason.isBlank()
                        ? "No reason provided"
                        : reason);
        event.addProperty("moderator", moderator);
        event.addProperty("duration", duration);
        event.addProperty("server", "Main");
        event.addProperty("timestamp",
                System.currentTimeMillis());

        EVENTS.add(event);

        return true;
    }

    private static String findDiscordAccount(UUID uuid) {

        // Requires a reverse lookup method in CPJailMod.
        return CPJailMod.getLinkedDiscordId(uuid);
    }

    public static JsonObject pollEvent() {
        return EVENTS.poll();
    }

    public static int pendingEvents() {
        return EVENTS.size();
    }
}