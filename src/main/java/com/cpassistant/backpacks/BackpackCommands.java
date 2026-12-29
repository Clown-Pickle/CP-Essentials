package com.cpassistant.backpacks;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.SimpleMenuProvider;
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

                                        return openBackpack(player);
                                    })
                    );

                    dispatcher.register(
                            Commands.literal("backpackinfo")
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
                                                            "You have no backpack equipped."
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
                                                        "Backpack: "
                                                                + backpack.getBackpackName()
                                                                + " | Slots: "
                                                                + backpack.getStorageSlots()
                                                                + " | Armor: "
                                                                + upgrades.getArmorPoints()
                                                                + " | Fluid: "
                                                                + upgrades.getFluidAmount()
                                                                + "/"
                                                                + upgrades.getFluidCapacity()
                                                                + " mB"
                                                )
                                        );

                                        return 1;
                                    })
                    );
                }
        );
    }

    public static int openBackpack(ServerPlayer player) {

        ItemStack equipped =
                player.getItemBySlot(EquipmentSlot.CHEST);

        if (!(equipped.getItem() instanceof BackpackItem backpack)) {

            player.sendSystemMessage(
                    Component.literal(
                            "Equip a backpack in your chestplate slot first."
                    )
            );

            return 0;
        }

        String backpackId =
                BackpackComponents.getOrCreateId(equipped);

        if (!BackpackAccess.acquire(
                backpackId,
                player.getUUID()
        )) {

            player.sendSystemMessage(
                    Component.literal(
                            "This backpack is already open."
                    )
            );

            return 0;
        }

        try {

            BackpackStorage.SavedBackpack saved =
                    BackpackStorage.get(backpackId);

            saved.tier = backpack.getTier().getId();

            BackpackInventory inventory =
                    new BackpackInventory(
                            backpackId,
                            backpack.getStorageSlots(),
                            player.level().registryAccess()
                    );

            player.openMenu(
                    new SimpleMenuProvider(
                            (id, playerInventory, menuPlayer) ->
                                    new BackpackMenu(
                                            id,
                                            playerInventory,
                                            inventory,
                                            backpackId,
                                            player.getUUID()
                                    ),
                            Component.literal(
                                    backpack.getBackpackName()
                            )
                    )
            );

            return 1;

        } catch (Exception exception) {

            BackpackAccess.release(
                    backpackId,
                    player.getUUID()
            );

            System.err.println(
                    "[CP Essentials] Backpack open failed: "
                            + exception
            );

            player.sendSystemMessage(
                    Component.literal(
                            "Could not open backpack. Check server logs."
                    )
            );

            return 0;
        }
    }
}