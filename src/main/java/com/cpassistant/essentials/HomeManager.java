package com.cpassistant.essentials;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class HomeManager {

    public static final int MAX_HOMES = 25;

    public static final String DEFAULT_ICON = "minecraft:red_bed";

    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().create();

    private static final Path FILE =
            FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve("cpessentials-homes.json");

    private static Map<String, Map<String, Home>> homes =
            new HashMap<>();

    public static class Home {

        public String name;
        public String dimension;

        public double x;
        public double y;
        public double z;

        public float yaw;
        public float pitch;

        public String icon;

        public Home() {}

        public Home(String name, ServerPlayer player) {

            this.name = name;

            this.dimension =
                    player.level()
                            .dimension()
                            .identifier()
                            .toString();

            this.x = player.getX();
            this.y = player.getY();
            this.z = player.getZ();

            this.yaw = player.getYRot();
            this.pitch = player.getXRot();

            this.icon = DEFAULT_ICON;
        }

        public String getIcon() {

            if (icon == null || icon.isBlank()) {
                return DEFAULT_ICON;
            }

            return icon;
        }
    }

    public static void load() {

        if (!Files.exists(FILE)) {
            return;
        }

        try {

            Type type =
                    new TypeToken<
                            Map<String, Map<String, Home>>
                    >() {}.getType();

            Map<String, Map<String, Home>> loaded =
                    GSON.fromJson(
                            Files.readString(FILE),
                            type
                    );

            if (loaded != null) {
                homes = loaded;
            }

            for (Map<String, Home> playerHomes : homes.values()) {

                if (playerHomes == null) {
                    continue;
                }

                for (Home home : playerHomes.values()) {

                    if (home.icon == null || home.icon.isBlank()) {
                        home.icon = DEFAULT_ICON;
                    }
                }
            }

            System.out.println(
                    "[CP Essentials] Loaded saved homes."
            );

        } catch (Exception e) {

            System.err.println(
                    "[CP Essentials] Home loading failed: " + e
            );
        }
    }

    public static void save() {

        try {

            Files.createDirectories(FILE.getParent());

            Path temporary =
                    FILE.resolveSibling(
                            FILE.getFileName() + ".tmp"
                    );

            Files.writeString(
                    temporary,
                    GSON.toJson(homes)
            );

            Files.move(
                    temporary,
                    FILE,
                    StandardCopyOption.REPLACE_EXISTING
            );

        } catch (Exception e) {

            System.err.println(
                    "[CP Essentials] Home saving failed: " + e
            );
        }
    }

    public static Map<String, Home> getHomes(UUID uuid) {

        return homes.computeIfAbsent(
                uuid.toString(),
                key -> new LinkedHashMap<>()
        );
    }

    public static Home getHome(UUID uuid, String name) {

        return getHomes(uuid).get(
                name.toLowerCase(java.util.Locale.ROOT)
        );
    }

    public static boolean setHome(
            ServerPlayer player,
            String name
    ) {

        name = name.toLowerCase(java.util.Locale.ROOT);

        Map<String, Home> playerHomes =
                getHomes(player.getUUID());

        if (!playerHomes.containsKey(name)
                && playerHomes.size() >= MAX_HOMES) {

            return false;
        }

        // Preserve the selected icon when updating a home.
        Home previous = playerHomes.get(name);

        Home updated = new Home(name, player);

        if (previous != null) {
            updated.icon = previous.getIcon();
        }

        playerHomes.put(name, updated);

        save();

        return true;
    }

    public static boolean deleteHome(
            UUID uuid,
            String name
    ) {

        Home removed =
                getHomes(uuid).remove(
                        name.toLowerCase(java.util.Locale.ROOT)
                );

        if (removed == null) {
            return false;
        }

        save();

        return true;
    }

    public static boolean setIcon(
            UUID uuid,
            String homeName,
            String iconId
    ) {

        Home home = getHome(uuid, homeName);

        if (home == null) {
            return false;
        }

        home.icon = iconId;

        save();

        return true;
    }
}