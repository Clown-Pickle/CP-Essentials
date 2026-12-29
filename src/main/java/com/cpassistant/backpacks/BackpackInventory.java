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

        this.backpackId = backpackId;
        this.registries = registries;

        ItemStack[] saved =
                BackpackStorage.loadInventory(
                        backpackId,
                        size,
                        registries
                );

        for (int i = 0; i < size; i++) {
            setItem(i, saved[i].copy());
        }

        loading = false;
    }

    @Override
    public void setChanged() {

        super.setChanged();

        if (!loading) {
            saveNow();
        }
    }

    @Override
    public boolean canPlaceItem(
            int slot,
            ItemStack stack
    ) {

        return !(stack.getItem() instanceof BackpackItem)
                && super.canPlaceItem(slot, stack);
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
}A