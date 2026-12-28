package com.cpassistant.backpacks;
 
import java.util.EnumSet;
import java.util.Set;
 
public class BackpackUpgradeData {
 
    private final Set<BackpackUpgrade> upgrades =
            EnumSet.noneOf(BackpackUpgrade.class);
 
    private String storedFluid = "";
 
    private int fluidAmount = 0;
 
    private static final int MAX_UPGRADES = 5;
 
    public boolean install(BackpackUpgrade upgrade) {
 
        if (upgrade == null) {
            return false;
        }
 
        if (upgrades.contains(upgrade)) {
            return false;
        }
 
        if (upgrades.size() >= MAX_UPGRADES) {
            return false;
        }
 
        if (isArmorUpgrade(upgrade)) {
            removeArmorUpgrades();
        }
 
        if (isFluidUpgrade(upgrade)) {
 
            if (fluidAmount > upgrade.getFluidCapacity()) {
                return false;
            }
 
            removeFluidUpgrades();
        }
 
        upgrades.add(upgrade);
 
        return true;
    }
 
    public boolean remove(BackpackUpgrade upgrade) {
 
        if (upgrade == null) {
            return false;
        }
 
        if (isFluidUpgrade(upgrade) && fluidAmount > 0) {
            return false;
        }
 
        return upgrades.remove(upgrade);
    }
 
    public boolean has(BackpackUpgrade upgrade) {
        return upgrades.contains(upgrade);
    }
 
    public Set<BackpackUpgrade> getUpgrades() {
        return Set.copyOf(upgrades);
    }
 
    public int getArmorPoints() {
 
        int armor = 0;
 
        for (BackpackUpgrade upgrade : upgrades) {
            armor = Math.max(
                    armor,
                    upgrade.getArmorPoints()
            );
        }
 
        return armor;
    }
 
    public int getFluidCapacity() {
 
        int capacity = 0;
 
        for (BackpackUpgrade upgrade : upgrades) {
 
            capacity = Math.max(
                    capacity,
                    upgrade.getFluidCapacity()
            );
        }
 
        return capacity;
    }
 
    public int getFluidAmount() {
        return fluidAmount;
    }
 
    public String getStoredFluid() {
        return storedFluid;
    }
 
    public int fillFluid(String fluidId, int amount) {
 
        if (fluidId == null ||
                fluidId.isBlank() ||
                amount <= 0) {
            return 0;
        }
 
        int capacity = getFluidCapacity();
 
        if (capacity <= 0) {
            return 0;
        }
 
        if (fluidAmount > 0 &&
                !storedFluid.equals(fluidId)) {
            return 0;
        }
 
        int accepted = Math.min(
                amount,
                capacity - fluidAmount
        );
 
        if (accepted <= 0) {
            return 0;
        }
 
        storedFluid = fluidId;
        fluidAmount += accepted;
 
        return accepted;
    }
 
    public int drainFluid(int amount) {
 
        if (amount <= 0) {
            return 0;
        }
 
        int drained = Math.min(
                amount,
                fluidAmount
        );
 
        fluidAmount -= drained;
 
        if (fluidAmount == 0) {
            storedFluid = "";
        }
 
        return drained;
    }
 
    public boolean canAutoFeed() {
        return has(BackpackUpgrade.AUTO_FEEDER);
    }
 
    public boolean hasMagnet() {
        return has(BackpackUpgrade.MAGNET);
    }
 
    public boolean hasCompression() {
        return has(BackpackUpgrade.COMPRESSION);
    }
 
    public boolean hasVoidFilter() {
        return has(BackpackUpgrade.VOID_FILTER);
    }
 
    public boolean hasPickupFilter() {
        return has(BackpackUpgrade.PICKUP_FILTER);
    }
 
    public boolean hasAutoRepair() {
        return has(BackpackUpgrade.AUTO_REPAIR);
    }
 
    public boolean hasFireProtection() {
        return has(BackpackUpgrade.FIRE_PROTECTION);
    }
 
    private boolean isArmorUpgrade(
            BackpackUpgrade upgrade
    ) {
        return upgrade.getArmorPoints() > 0;
    }
 
    private boolean isFluidUpgrade(
            BackpackUpgrade upgrade
    ) {
        return upgrade.getFluidCapacity() > 0;
    }
 
    private void removeArmorUpgrades() {
 
        upgrades.removeIf(
                this::isArmorUpgrade
        );
    }
 
    private void removeFluidUpgrades() {
 
        upgrades.removeIf(
                this::isFluidUpgrade
        );
    }
}
