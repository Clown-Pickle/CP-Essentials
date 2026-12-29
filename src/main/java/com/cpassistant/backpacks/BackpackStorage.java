package com.cpassistant.backpacks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.mojang.serialization.JsonOps;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class BackpackStorage {

    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().create();

    private static final Path FILE =
            FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve("cpessentials-backpacks.json");

    private static final Map<String, SavedBackpack> BACKPACKS =
            new HashMap<>();

    public static class SavedBackpack {

        public String tier = "basic";

        public List<String> upgrades = new ArrayList<>();

        public String fluid = "";

        public int fluidAmount = 0;

        public List<String> items = new ArrayList<>();
    }

    private BackpackStorage() {}

    public static void load() {

        if (!Files.exists(FILE)) {
            return;
        }

        try {

            Type type = new TypeToken<
                    Map<String, SavedBackpack>
            >() {}.getType();

            Map<String, SavedBackpack> loaded =
                    GSON.fromJson(
                            Files.readString(FILE),
                            type
                    );

            if (loaded == null) {
                return;
            }

            BACKPACKS.clear();

            for (Map.Entry<String, SavedBackpack> entry :
                    loaded.entrySet()) {

                SavedBackpack backpack = entry.getValue();

                if (backpack == null) {
                    continue;
                }

                if (backpack.items == null) {
                    backpack.items = new ArrayList<>();
                }

                if (backpack.upgrades == null) {
                    backpack.upgrades = new ArrayList<>();
                }

                BACKPACKS.put(entry.getKey(), backpack);
            }

            System.out.println(
                    "[CP Essentials] Loaded "
                            + BACKPACKS.size()
                            + " backpacks."
            );

        } catch (Exception e) {

            System.err.println(
                    "[CP Essentials] Backpack load failed: " + e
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
                    GSON.toJson(BACKPACKS)
            );

            try {

                Files.move(
                        temporary,
                        FILE,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                );

            } catch (java.nio.file.AtomicMoveNotSupportedException e) {

                Files.move(
                        temporary,
                        FILE,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

        } catch (Exception e) {

            System.err.println(
                    "[CP Essentials] Backpack save failed: " + e
            );
        }
    }

    public static SavedBackpack get(String backpackId) {

        if (backpackId == null || backpackId.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid backpack ID."
            );
        }

        return BACKPACKS.computeIfAbsent(
                backpackId,
                ignored -> new SavedBackpack()
        );
    }

    public static ItemStack[] loadInventory(
            String backpackId,
            int size,
            HolderLookup.Provider registries
    ) {

        SavedBackpack backpack = get(backpackId);

        ItemStack[] result = new ItemStack[size];

        for (int i = 0; i < size; i++) {
            result[i] = ItemStack.EMPTY;
        }

        for (int i = 0;
             i < backpack.items.size() && i < size;
             i++) {

            String saved = backpack.items.get(i);

            if (saved == null || saved.isBlank()) {
                continue;
            }

            try {

                JsonElement json =
                        JsonParser.parseString(saved);

                ItemStack stack = ItemStack.CODEC.parse(
                        registries.createSerializationContext(
                                JsonOps.INSTANCE
                        ),
                        json
                ).getOrThrow();

                if (!(stack.getItem() instanceof BackpackItem)) {
                    result[i] = stack;
                }

            } catch (Exception e) {

                throw new IllegalStateException(
                        "Could not load backpack "
                                + backpackId
                                + " slot " + i,
                        e
                );
            }
        }

        return result;
    }

    public static void saveInventory(
            String backpackId,
            BackpackInventory inventory,
            HolderLookup.Provider registries
    ) {

        SavedBackpack backpack = get(backpackId);

        List<String> serialized = new ArrayList<>();

        // Serialize everything before changing saved data.
        for (int i = 0;
             i < inventory.getContainerSize();
             i++) {

            ItemStack stack = inventory.getItem(i);

            if (stack.isEmpty()) {
                serialized.add("");
                continue;
            }

            if (stack.getItem() instanceof BackpackItem) {
                throw new IllegalStateException(
                        "Nested backpack detected in slot " + i
                );
            }

            try {

                JsonElement json =
                        ItemStack.CODEC.encodeStart(
                                registries.createSerializationContext(
                                        JsonOps.INSTANCE
                                ),
                                stack
                        ).getOrThrow();

                serialized.add(GSON.toJson(json));

            } catch (Exception e) {

                throw new IllegalStateException(
                        "Could not serialize backpack slot " + i,
                        e
                );
            }
        }

        // Only replace saved contents after all slots succeed.
        backpack.items = serialized;

        save();
    }

    public static BackpackUpgradeData getUpgrades(
            String backpackId
    ) {

        SavedBackpack saved = get(backpackId);

        BackpackUpgradeData result =
                new BackpackUpgradeData();

        for (String id : saved.upgrades) {

            BackpackUpgrade upgrade =
                    BackpackUpgrade.fromId(id);

            if (upgrade != null) {
                result.install(upgrade);
            }
        }

        if (saved.fluidAmount > 0
                && saved.fluid != null
                && !saved.fluid.isBlank()) {

            result.fillFluid(
                    saved.fluid,
                    saved.fluidAmount
            );
        }

        return result;
    }

    public static boolean installUpgrade(
            String backpackId,
            BackpackUpgrade upgrade
    ) {

        BackpackUpgradeData data = getUpgrades(backpackId);

        if (!data.install(upgrade)) {
            return false;
        }

        SavedBackpack saved = get(backpackId);

        saved.upgrades = new ArrayList<>();

        for (BackpackUpgrade installed : data.getUpgrades()) {
            saved.upgrades.add(installed.getId());
        }

        saved.fluid = data.getStoredFluid();
        saved.fluidAmount = data.getFluidAmount();

        save();

        return true;
    }
}