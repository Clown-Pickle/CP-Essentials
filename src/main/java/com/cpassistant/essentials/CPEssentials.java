package com.cpassistant.essentials;

import com.cpassistant.backpacks.BackpackComponents;
import com.cpassistant.backpacks.BackpackRegistry;
import com.cpassistant.backpacks.BackpackStorage;
import com.cpassistant.backpacks.BackpackCommands;

import net.fabricmc.api.ModInitializer;

public class CPEssentials implements ModInitializer {

    @Override
    public void onInitialize() {

        System.out.println("[CP Essentials] Starting...");

        // Backpack system
        BackpackComponents.initialize();
        BackpackRegistry.initialize();
        BackpackStorage.load();
        BackpackCommands.register();

        // Existing Essentials
        HomeManager.load();
        BackManager.load();

        HomeCommands.register();
        TPACommands.register();
        RTPCommands.register();
        BackCommands.register();

        System.out.println(
                "[CP Essentials] Initialized successfully!"
        );
    }
}