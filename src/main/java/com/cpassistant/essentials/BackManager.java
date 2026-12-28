package com.cpassistant.essentials;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BackManager {

    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().create();

    private static final Path FILE =
            FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve("cpessentials-back.json");

    private static Map<String, Location> locations =
            new HashMap<>();

    public static class Location {

        public String dimension;

        public double x;
        public double y;
        public double z;

        public float yaw;
        public float pitch;
    }

    public static void load() {

        if (!Files.exists(FILE)) {
            return;
        }

        try {

            java.lang.reflect.Type type =
                    new com.google.gson.reflect.TypeToken<
                            Map<String, Location>
                    >() {}.getType();

            Map<String, Location> loaded =
                    GSON.fromJson(
                            Files.readString(FILE),
                            type
                    );

            if (loaded != null) {
                locations = loaded;
            }

            System.out.println(
                    "[CP Essentials] Previous locations loaded."
            );

        } catch (Exception e) {

            System.err.println(
                    "[CP Essentials] Failed to load /back data: " + e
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
                    GSON.toJson(locations)
            );

            Files.move(
                    temporary,
                    FILE,
                    StandardCopyOption.REPLACE_EXISTING
            );

        } catch (Exception e) {

            System.err.println(
                    "[CP Essentials] Failed to save /back data: " + e
            );
        }
    }

    public static Location capture(ServerPlayer player) {

        Location location = new Location();

        location.dimension =
                player.level()
                        .dimension()
                        .identifier()
                        .toString();

        location.x = player.getX();
        location.y = player.getY();
        location.z = player.getZ();

        location.yaw = player.getYRot();
        location.pitch = player.getXRot();

        return location;
    }

    public static void remember(ServerPlayer player) {

        setLocation(
                player.getUUID(),
                capture(player)
        );
    }

    public static void setLocation(
            UUID uuid,
            Location location
    ) {

        locations.put(
                uuid.toString(),
                location
        );

        save();
    }

    public static Location getLocation(UUID uuid) {

        return locations.get(
                uuid.toString()
        );
    }
}