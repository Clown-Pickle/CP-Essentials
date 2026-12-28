package com.cpassistant.backpacks;

public enum BackpackUpgrade {

    ARMOR_LEATHER(
        "armor_leather",
        "Leather Plating",
        1,
        0
    ),

    ARMOR_IRON(
        "armor_iron",
        "Iron Plating",
        3,
        0
    ),

    ARMOR_DIAMOND(
        "armor_diamond",
        "Diamond Plating",
        6,
        0
    ),

    ARMOR_NETHERITE(
        "armor_netherite",
        "Netherite Plating",
        8,
        0
    ),

    FLUID_BASIC(
        "fluid_basic",
        "Basic Fluid Tank",
        0,
        4000
    ),

    FLUID_ADVANCED(
        "fluid_advanced",
        "Advanced Fluid Tank",
        0,
        16000
    ),

    FLUID_ULTIMATE(
        "fluid_ultimate",
        "Ultimate Fluid Tank",
        0,
        64000
    ),

    AUTO_FEEDER(
        "auto_feeder",
        "Auto Feeder",
        0,
        0
    ),

    MAGNET(
        "magnet",
        "Item Magnet",
        0,
        0
    ),

    COMPRESSION(
        "compression",
        "Item Compression",
        0,
        0
    ),

    VOID_FILTER(
        "void_filter",
        "Void Filter",
        0,
        0
    ),

    PICKUP_FILTER(
        "pickup_filter",
        "Pickup Filter",
        0,
        0
    ),

    AUTO_REPAIR(
        "auto_repair",
        "Auto Repair",
        0,
        0
    ),

    EXTRA_STORAGE(
        "extra_storage",
        "Extra Storage",
        0,
        0
    ),

    FIRE_PROTECTION(
        "fire_protection",
        "Fire Protection",
        0,
        0
    );

    private final String id;
    private final String displayName;
    private final int armorPoints;
    private final int fluidCapacity;

    BackpackUpgrade(
            String id,
            String displayName,
            int armorPoints,
            int fluidCapacity
    ) {
        this.id = id;
        this.displayName = displayName;
        this.armorPoints = armorPoints;
        this.fluidCapacity = fluidCapacity;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getArmorPoints() {
        return armorPoints;
    }

    public int getFluidCapacity() {
        return fluidCapacity;
    }

    public static BackpackUpgrade fromId(String id) {

        if (id == null) {
            return null;
        }

        for (BackpackUpgrade upgrade : values()) {

            if (upgrade.id.equalsIgnoreCase(id)) {
                return upgrade;
            }
        }

        return null;
    }
}