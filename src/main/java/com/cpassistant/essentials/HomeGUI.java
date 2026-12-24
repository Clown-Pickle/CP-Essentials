package com.cpassistant.essentials;

import com.cpassistant.jail.CPJailMod;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class HomeGUI {

    private static final int SIZE = 27;
    private static final int MAX_HOMES = 25;

    // =====================================
    // OPEN HOME GUI
    // =====================================

    public static void open(ServerPlayer player) {

        if (isJailed(player)) {

            player.sendSystemMessage(
                    Component.literal(
                            "You cannot use homes while jailed."
                    )
            );

            return;
        }

        Map<String, HomeManager.Home> homes =
                HomeManager.getHomes(
                        player.getUUID()
                );

        List<String> names =
                new ArrayList<>(
                        homes.keySet()
                );

        SimpleContainer container =
                new SimpleContainer(SIZE);

        // =====================================
        // DISPLAY SAVED HOMES
        // =====================================

        for (int i = 0;
             i < names.size() && i < MAX_HOMES;
             i++) {

            String name = names.get(i);

            HomeManager.Home home =
                    homes.get(name);

            if (home == null) {
                continue;
            }

            Item item = resolveIcon(
                    home.getIcon()
            );

            ItemStack stack =
                    new ItemStack(item);

            stack.set(
                    DataComponents.CUSTOM_NAME,
                    Component.literal(
                            name
                    )
            );

            container.setItem(
                    i,
                    stack
            );
        }

        // =====================================
        // INFORMATION ITEM
        // =====================================

        ItemStack information =
                new ItemStack(Items.BOOK);

        information.set(
                DataComponents.CUSTOM_NAME,
                Component.literal(
                        "Saved Homes: "
                                + homes.size()
                                + "/25"
                )
        );

        container.setItem(
                25,
                information
        );

        // =====================================
        // CLOSE BUTTON
        // =====================================

        ItemStack close =
                new ItemStack(Items.BARRIER);

        close.set(
                DataComponents.CUSTOM_NAME,
                Component.literal(
                        "Close Menu"
                )
        );

        container.setItem(
                26,
                close
        );

        // =====================================
        // OPEN INVENTORY
        // =====================================

        player.openMenu(
                new SimpleMenuProvider(
                        (id, inventory, menuPlayer) ->
                                new HomesMenu(
                                        id,
                                        inventory,
                                        container
                                ),

                        Component.literal(
                                "CP Essentials | Homes"
                        )
                )
        );
    }

    // =====================================
    // RESOLVE CUSTOM HOME ICON
    // =====================================

    private static Item resolveIcon(
            String icon
    ) {

        try {

            if (icon != null && !icon.isBlank()) {

                Identifier id =
                        Identifier.parse(icon);

                if (BuiltInRegistries.ITEM.containsKey(id)) {

                    return BuiltInRegistries.ITEM.getValue(id);
                }
            }

        } catch (Exception exception) {

            System.err.println(
                    "[CP Essentials] Invalid home icon: "
                            + icon
            );
        }

        // Default icon
        return BuiltInRegistries.ITEM.getValue(
                Identifier.parse(
                        "minecraft:red_bed"
                )
        );
    }

    // =====================================
    // CHECK JAIL STATUS
    // =====================================

    private static boolean isJailed(
            ServerPlayer player
    ) {

        return CPJailMod.getSentence(
                player.getUUID()
        ) != null
                && CPJailMod.remainingSeconds(
                        player.getUUID()
                ) > 0;
    }

    // =====================================
    // HOME INVENTORY MENU
    // =====================================

    private static class HomesMenu extends ChestMenu {

        public HomesMenu(
                int id,
                Inventory inventory,
                Container container
        ) {

            super(
                    MenuType.GENERIC_9x3,
                    id,
                    inventory,
                    container,
                    3
            );
        }

        // Disable shift-click transfers.
        @Override
        public ItemStack quickMoveStack(
                Player player,
                int index
        ) {

            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(
                Player player
        ) {

            return true;
        }
    }
}