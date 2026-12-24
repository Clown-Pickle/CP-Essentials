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

    public static void open(ServerPlayer player) {

        if (isJailed(player)) {
            player.sendSystemMessage(
                    Component.literal("You cannot use homes while jailed.")
            );
            return;
        }

        Map<String, HomeManager.Home> homes =
                HomeManager.getHomes(player.getUUID());

        List<String> names = new ArrayList<>(homes.keySet());

        SimpleContainer container = new SimpleContainer(SIZE);

        for (int i = 0; i < names.size() && i < MAX_HOMES; i++) {

            String name = names.get(i);
            HomeManager.Home home = homes.get(name);

            if (home == null) continue;

            ItemStack stack = new ItemStack(
                    resolveIcon(home.getIcon())
            );

            stack.set(
                    DataComponents.CUSTOM_NAME,
                    Component.literal(name)
            );

            container.setItem(i, stack);
        }

        ItemStack info = new ItemStack(Items.BOOK);

        info.set(
                DataComponents.CUSTOM_NAME,
                Component.literal("Homes: " + homes.size() + "/25")
        );

        container.setItem(25, info);

        ItemStack close = new ItemStack(Items.BARRIER);

        close.set(
                DataComponents.CUSTOM_NAME,
                Component.literal("Close Menu")
        );

        container.setItem(26, close);

        player.openMenu(
                new SimpleMenuProvider(
                        (id, inventory, menuPlayer) ->
                                new HomesMenu(
                                        id,
                                        inventory,
                                        container,
                                        names
                                ),
                        Component.literal("CP Essentials | Homes")
                )
        );
    }

    private static Item resolveIcon(String icon) {

        try {
            Identifier id = Identifier.parse(icon);

            if (BuiltInRegistries.ITEM.containsKey(id)) {
                return BuiltInRegistries.ITEM.getValue(id);
            }
        } catch (Exception ignored) {}

        return BuiltInRegistries.ITEM.getValue(
                Identifier.parse("minecraft:red_bed")
        );
    }

    private static boolean isJailed(ServerPlayer player) {

        return CPJailMod.getSentence(player.getUUID()) != null
                && CPJailMod.remainingSeconds(player.getUUID()) > 0;
    }

    private static class HomesMenu extends ChestMenu {

        private final List<String> homeNames;

        public HomesMenu(
                int id,
                Inventory inventory,
                Container container,
                List<String> homeNames
        ) {

            super(
                    MenuType.GENERIC_9x3,
                    id,
                    inventory,
                    container,
                    3
            );

            this.homeNames = homeNames;
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            return ItemStack.EMPTY;
        }

        /*
         * Handle slot interactions.
         *
         * Returning false prevents Minecraft from
         * transferring the displayed item.
         */
        @Override
        public boolean clickMenuButton(Player player, int id) {

            if (!(player instanceof ServerPlayer serverPlayer)) {
                return false;
            }

            if (id == 26) {
                serverPlayer.closeContainer();
                return true;
            }

            if (id == 25) {
                return true;
            }

            if (id < 0 || id >= homeNames.size()) {
                return false;
            }

            if (isJailed(serverPlayer)) {
                serverPlayer.closeContainer();
                return true;
            }

            String homeName = homeNames.get(id);

            serverPlayer.closeContainer();

            HomeCommands.teleportHome(
                    serverPlayer,
                    homeName
            );

            return true;
        }
    }
}