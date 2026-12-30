package com.cpassistant.backpacks;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

public class BackpackInventory extends SimpleContainer {

    private final String backpackId;
    private final HolderLookup.Provider registries;

    private boolean loading = true;

    public BackpackInventory(
            String backpackId,
            int size,
            HolderLookup.Provider registries
    ) {
        super(size);

        if (backpackId == null || backpackId.isBlank()) {
            throw new IllegalArgumentException("Invalid backpack ID.");
        }

        if (size < 1 || size > 54) {
            throw new IllegalArgumentException("Invalid backpack size.");
        }

        if (registries == null) {
            throw new IllegalArgumentException("Missing registries.");
        }

        this.backpackId = backpackId;
        this.registries = registries;

        try {
            ItemStack[] saved = BackpackStorage.loadInventory(
                    backpackId,
                    size,
                    registries
            );

            for (int i = 0; i < size; i++) {
                setItem(i, saved[i].copy());
            }
        } finally {
            loading = false;
        }
    }

    @Override
    public void setChanged() {
        super.setChanged();

        if (!loading) {
            saveNow();
        }
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (stack.getItem() instanceof BackpackItem) {
            return false;
        }

        return super.canPlaceItem(slot, stack);
    }

    public void saveNow() {
        BackpackStorage.saveInventory(
                backpackId,
                this,
                registries
        );
    }

    public String getBackpackId() {
        return backpackId;
    }

    public HolderLookup.Provider getRegistries() {
        return registries;
    }
}