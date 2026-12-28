package com.cpassistant.backpacks;

public enum BackpackTier {

    BASIC("basic", "Basic Backpack", 9),

    IRON("iron", "Iron Backpack", 18),

    GOLD("gold", "Gold Backpack", 27),

    DIAMOND("diamond", "Diamond Backpack", 36),

    NETHERITE("netherite", "Netherite Backpack", 54);

    private final String id;
    private final String displayName;
    private final int slots;

    BackpackTier(
            String id,
            String displayName,
            int slots
    ) {
        this.id = id;
        this.displayName = displayName;
        this.slots = slots;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getSlots() {
        return slots;
    }

    public int getArmor() {
        return 0;
    }
}