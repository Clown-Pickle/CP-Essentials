package com.cpassistant.backpacks;

import com.mojang.brigadier.arguments.StringArgumentType;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public class BackpackCommands {

    public static void register() {

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {

                    dispatcher.register(
                            Commands.literal("backpack")

                                    .executes(ctx -> {

                                        ServerPlayer player =
                                                ctx.getSource()
                                                        .getPlayerOrException();

                                        ItemStack equipped =
                                                player.getItemBySlot(
                                                        EquipmentSlot.CHEST
                                                );

                                        if (!(equipped.getItem()
                                                instanceof BackpackItem backpack)) {

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "You must equip a backpack in your chestplate slot."
                                                    )
                                            );

                                            return 0;
                                        }

                                        String id =
                                                BackpackComponents.getOrCreateId(
                                                        equipped
                                                );

                                        BackpackStorage.SavedBackpack saved =
                                                BackpackStorage.get(id);

                                        saved.tier =
                                                backpack.getTier().getId();

                                        BackpackStorage.save();

                                        player.sendSystemMessage(
                                                Component.literal(
                                                        "Backpack: "
                                                                + backpack.getBackpackName()
                                                )
                                        );

                                        player.sendSystemMessage(
                                                Component.literal(
                                                        "Storage: "
                                                                + backpack.getStorageSlots()
                                                                + " slots"
                                                )
                                        );

                                        player.sendSystemMessage(
                                                Component.literal(
                                                        "Backpack ID: " + id
                                                )
                                        );

                                        return 1;
                                    })

                                    .then(
                                            Commands.literal("info")
                                                    .executes(ctx -> {

                                                        ServerPlayer player =
                                                                ctx.getSource()
                                                                        .getPlayerOrException();

                                                        ItemStack equipped =
                                                                player.getItemBySlot(
                                                                        EquipmentSlot.CHEST
                                                                );

                                                        if (!(equipped.getItem()
                                                                instanceof BackpackItem backpack)) {

                                                            player.sendSystemMessage(
                                                                    Component.literal(
                                                                            "No backpack equipped."
                                                                    )
                                                            );

                                                            return 0;
                                                        }

                                                        String id =
                                                                BackpackComponents.getOrCreateId(
                                                                        equipped
                                                                );

                                                        BackpackUpgradeData upgrades =
                                                                BackpackStorage.getUpgrades(id);

                                                        player.sendSystemMessage(
                                                                Component.literal(
                                                                        "=== BACKPACK INFORMATION ==="
                                                                )
                                                        );

                                                        player.sendSystemMessage(
                                                                Component.literal(
                                                                        "Tier: "
                                                                                + backpack.getTier().getDisplayName()
                                                                )
                                                        );

                                                        player.sendSystemMessage(
                                                                Component.literal(
                                                                        "Storage Slots: "
                                                                                + backpack.getStorageSlots()
                                                                )
                                                        );

                                                        player.sendSystemMessage(
                                                                Component.literal(
                                                                        "Armor Upgrade: "
                                                                                + upgrades.getArmorPoints()
                                                                )
                                                        );

                                                        player.sendSystemMessage(
                                                                Component.literal(
                                                                        "Fluid: "
                                                                                + upgrades.getFluidAmount()
                                                                                + "/"
                                                                                + upgrades.getFluidCapacity()
                                                                                + " mB"
                                                                )
                                                        );

                                                        player.sendSystemMessage(
                                                                Component.literal(
                                                                        "Installed Upgrades: "
                                                                                + upgrades.getUpgrades().size()
                                                                )
                                                        );

                                                        return 1;
                                                    })
                                    )
                    );
                }
        );
    }
}