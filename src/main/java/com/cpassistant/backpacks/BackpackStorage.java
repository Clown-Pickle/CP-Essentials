package com.cpassistant.backpacks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class BackpackStorage {

    private static final Gson GSON =
            new GsonBuilder()
                    .setPrettyPrinting()
                    .create();

    private static final Path FILE =
            FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve("cpessentials-backpacks.json");

    private static Map<String, SavedBackpack> backpacks =
            new HashMap<>();

    public static class SavedBackpack {

        public String tier = "basic";

        public List<String> upgrades =
                new ArrayList<>();

        public String fluid = "";

        public int fluidAmount = 0;

        public SavedBackpack() {}
    }

    private BackpackStorage() {}

    public static void load() {

        if (!Files.exists(FILE)) {
            return;
        }

        try {

            java.lang.reflect.Type type =
                    new com.google.gson.reflect.TypeToken<
                            Map<String, SavedBackpack>
                    >() {}.getType();

            Map<String, SavedBackpack> loaded =
                    GSON.fromJson(
                            Files.readString(FILE),
                            type
                    );

            if (loaded != null) {
                backpacks = loaded;
            }

            System.out.println(
                    "[CP Essentials] Backpack data loaded."
            );

        } catch (Exception e) {

            System.err.println(
                    "[CP Essentials] Backpack load failed: " + e
            );
        }
    }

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
                    GSON.toJson(backpacks)
            );

            Files.move(
                    temporary,
                    FILE,
                    StandardCopyOption.REPLACE_EXISTING
            );

        } catch (Exception e) {

            System.err.println(
                    "[CP Essentials] Backpack save failed: " + e
            );
        }
    }

    public static SavedBackpack get(String backpackId) {

        if (backpackId == null || backpackId.isBlank()) {
            throw new IllegalArgumentException(
                    "Backpack ID cannot be empty."
            );
        }

        return backpacks.computeIfAbsent(
                backpackId,
                key -> new SavedBackpack()
        );
    }

    public static boolean installUpgrade(
            String backpackId,
            BackpackUpgrade upgrade
    ) {

        if (upgrade == null) {
            return false;
        }

        SavedBackpack backpack = get(backpackId);

        BackpackUpgradeData upgradeData =
                toUpgradeData(backpack);

        if (!upgradeData.install(upgrade)) {
            return false;
        }

        updateSavedData(backpack, upgradeData);

        save();

        return true;
    }

    public static BackpackUpgradeData getUpgrades(
            String backpackId
    ) {

        return toUpgradeData(
                get(backpackId)
        );
    }

    private static BackpackUpgradeData toUpgradeData(
            SavedBackpack backpack
    ) {

        BackpackUpgradeData data =
                new BackpackUpgradeData();

        if (backpack.upgrades != null) {

            for (String id : backpack.upgrades) {

                BackpackUpgrade upgrade =
                        BackpackUpgrade.fromId(id);

                if (upgrade != null) {
                    data.install(upgrade);
                }
            }
        }

        if (backpack.fluidAmount > 0
                && backpack.fluid != null
                && !backpack.fluid.isBlank()) {

            data.fillFluid(
                    backpack.fluid,
                    backpack.fluidAmount
            );
        }

        return data;
    }

    private static void updateSavedData(
            SavedBackpack backpack,
            BackpackUpgradeData data
    ) {

        backpack.upgrades.clear();

        for (BackpackUpgrade upgrade :
                data.getUpgrades()) {

            backpack.upgrades.add(
                    upgrade.getId()
            );
        }

        backpack.fluid =
                data.getStoredFluid();

        backpack.fluidAmount =
                data.getFluidAmount();
    }
}