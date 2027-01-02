package com.cpassistant.essentials;


import net.fabricmc.api.ModInitializer;
import com.cpassistant.essentials.ManualDiscordManager;

public class CPEssentials implements ModInitializer {

    @Override
    public void onInitialize() {

        System.out.println("[CP Essentials] Starting...");


        // Existing Essentials
        HomeManager.load();
        BackManager.load();

        HomeCommands.register();
        TPACommands.register();
        RTPCommands.register();
        BackCommands.register();
        SpawnCommands.register();
        ManualDiscordManager.register();
        System.out.println(
                "[CP Essentials] Initialized successfully!"
        );
    }
}