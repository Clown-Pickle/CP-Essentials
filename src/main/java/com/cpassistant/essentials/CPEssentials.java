package com.cpassistant.essentials;

import net.fabricmc.api.ModInitializer;

public class CPEssentials implements ModInitializer {

    @Override
    public void onInitialize() {

        System.out.println("[CP Essentials] Starting...");

        HomeManager.load();

        HomeCommands.register();

        TPACommands.register();

        RTPCommands.register();

        System.out.println(
                "[CP Essentials] Homes, TPA and RTP initialized!"
        );
    }
}