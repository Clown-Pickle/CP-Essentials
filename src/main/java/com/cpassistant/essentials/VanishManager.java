package com.cpassistant.essentials;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class VanishManager {

    private static final Gson GSON =
            new GsonBuilder()
                    .setPrettyPrinting()
                    .create();

    private static final Path FILE =
            FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve("cpessentials-vanish.json");

    private static final Set<UUID> VANISHED =
            new HashSet<>();

    private VanishManager() {}

    public static void load() {
        if (!Files.exists(FILE)) return;

        try {
            String[] saved = GSON.fromJson(
                    Files.readString(FILE),
                    String[].class
            );

            VANISHED.clear();

            if (saved != null) {
                for (String id : saved) {
                    VANISHED.add(UUID.fromString(id));
                }
            }
        } catch (Exception e) {
            System.err.println(
                    "[CP Essentials] Failed loading vanish data: " + e
            );
        }
    }

    public static void save() {
        try {
            Files.createDirectories(FILE.getParent());

            String[] ids = VANISHED.stream()
                    .map(UUID::toString)
                    .toArray(String[]::new);

            Files.writeString(FILE, GSON.toJson(ids));

        } catch (Exception e) {
            System.err.println(
                    "[CP Essentials] Failed saving vanish data: " + e
            );
        }
    }

    public static boolean isVanished(UUID uuid) {
        return VANISHED.contains(uuid);
    }

    public static boolean setVanished(
            ServerPlayer player,
            boolean vanished
    ) {
        boolean changed;

        if (vanished) {
            changed = VANISHED.add(player.getUUID());
        } else {
            changed = VANISHED.remove(player.getUUID());
        }

        if (changed) {
            save();
        }

        return changed;
    }

    public static boolean toggle(ServerPlayer player) {
        boolean newState = !isVanished(player.getUUID());

        setVanished(player, newState);

        return newState;
    }
}