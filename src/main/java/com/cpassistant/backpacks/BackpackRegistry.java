package com.cpassistant.backpacks;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.Equippable;

public final class BackpackRegistry {

    public static final BackpackItem BASIC =
            register("basic_backpack", BackpackTier.BASIC);

    public static final BackpackItem IRON =
            register("iron_backpack", BackpackTier.IRON);

    public static final BackpackItem GOLD =
            register("gold_backpack", BackpackTier.GOLD);

    public static final BackpackItem DIAMOND =
            register("diamond_backpack", BackpackTier.DIAMOND);

    public static final BackpackItem NETHERITE =
            register("netherite_backpack", BackpackTier.NETHERITE);

    private BackpackRegistry() {}

    private static BackpackItem register(
            String name,
            BackpackTier tier
    ) {

        Identifier id = Identifier.fromNamespaceAndPath(
                "cpessentials",
                name
        );

        ResourceKey<Item> key = ResourceKey.create(
                Registries.ITEM,
                id
        );

        Item.Properties properties = new Item.Properties()
                .setId(key)
                .stacksTo(1)
                .component(
                        DataComponents.EQUIPPABLE,
                        Equippable.builder(
                                EquipmentSlot.CHEST
                        ).build()
                );

        BackpackItem item = new BackpackItem(
                tier,
                properties
        );

        return Registry.register(
                BuiltInRegistries.ITEM,
                key,
                item
        );
    }

    public static void initialize() {
        System.out.println(
                "[CP Essentials] Backpack items registered."
        );
    }
}