package com.cpassistant.backpacks;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.UUID;

public class BackpackMenu extends ChestMenu {

    private final BackpackInventory backpackInventory;
    private final String backpackId;
    private final UUID ownerId;

    public BackpackMenu(
            int containerId,
            Inventory playerInventory,
            BackpackInventory backpackInventory,
            String backpackId,
            UUID ownerId
    ) {
        super(
                menuType(backpackInventory.getContainerSize()),
                containerId,
                playerInventory,
                backpackInventory,
                backpackInventory.getContainerSize() / 9
        );

        this.backpackInventory = backpackInventory;
        this.backpackId = backpackId;
        this.ownerId = ownerId;
    }

    private static MenuType<ChestMenu> menuType(int slots) {
        return switch (slots) {
            case 9 -> MenuType.GENERIC_9x1;
            case 18 -> MenuType.GENERIC_9x2;
            case 27 -> MenuType.GENERIC_9x3;
            case 36 -> MenuType.GENERIC_9x4;
            case 54 -> MenuType.GENERIC_9x6;
            default -> throw new IllegalArgumentException(
                    "Unsupported backpack size: " + slots
            );
        };
    }

    @Override
    public boolean stillValid(Player player) {

        if (!player.getUUID().equals(ownerId)) {
            return false;
        }

        ItemStack equipped =
                player.getItemBySlot(EquipmentSlot.CHEST);

        if (!(equipped.getItem() instanceof BackpackItem)) {
            return false;
        }

        return backpackId.equals(
                BackpackComponents.getId(equipped)
        );
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {

        // Temporarily disable shift-click transfers.
        // Normal inventory movement remains available.
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {

        try {
            backpackInventory.saveNow();
        } finally {
            BackpackAccess.release(
                    backpackId,
                    ownerId
            );

            super.removed(player);
        }
    }
}