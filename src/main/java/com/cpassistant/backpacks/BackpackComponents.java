package com.cpassistant.backpacks;

import com.mojang.serialization.Codec;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

public final class BackpackComponents {

    public static final DataComponentType<String> BACKPACK_ID =
            Registry.register(
                    BuiltInRegistries.DATA_COMPONENT_TYPE,
                    Identifier.fromNamespaceAndPath(
                            "cpessentials",
                            "backpack_id"
                    ),
                    DataComponentType.<String>builder()
                            .persistent(Codec.STRING)
                            .networkSynchronized(
                                    ByteBufCodecs.STRING_UTF8
                            )
                            .build()
            );

    private BackpackComponents() {}

    public static void initialize() {
        // Triggers component registration.
    }

    public static String getId(ItemStack stack) {
        return stack.get(BACKPACK_ID);
    }

    public static String getOrCreateId(ItemStack stack) {

        String id = getId(stack);

        if (id != null && !id.isBlank()) {
            return id;
        }

        id = UUID.randomUUID().toString();

        stack.set(BACKPACK_ID, id);

        return id;
    }

    public static boolean hasId(ItemStack stack) {
        return getId(stack) != null;
    }
}