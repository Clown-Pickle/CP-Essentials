package com.cpassistant.backpacks;

import net.minecraft.world.item.Item;

public class BackpackItem extends Item {

    private final BackpackTier tier;

    public BackpackItem(
            BackpackTier tier,
            Properties properties
    ) {
        super(properties);

        this.tier = tier;
    }

    public BackpackTier getTier() {
        return tier;
    }

    public int getStorageSlots() {
        return tier.getSlots();
    }

    public String getBackpackName() {
        return tier.getDisplayName();
    }
}