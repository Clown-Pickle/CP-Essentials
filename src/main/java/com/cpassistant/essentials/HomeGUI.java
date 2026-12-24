package com.cpassistant.essentials;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

public class HomeGUI {

    public static void open(ServerPlayer player) {

        Map<String, HomeManager.Home> homes =
                HomeManager.getHomes(
                        player.getUUID()
                );

        player.sendSystemMessage(
                Component.literal("===== CP ESSENTIALS HOMES =====")
        );

        if (homes.isEmpty()) {

            player.sendSystemMessage(
                    Component.literal(
                            "You have no saved homes."
                    )
            );

            player.sendSystemMessage(
                    Component.literal(
                            "Use /sethome <name> to create one."
                    )
            );

            return;
        }

        for (Map.Entry<String, HomeManager.Home> entry :
                homes.entrySet()) {

            String name = entry.getKey();

            HomeManager.Home home = entry.getValue();

            player.sendSystemMessage(
                    Component.literal("[ " + name + " ]")
                            .withStyle(style ->
                                    style
                                            .withColor(0x55FF55)
                                            .withClickEvent(
                                                    new ClickEvent.RunCommand(
                                                            "/home " + name
                                                    )
                                            )
                                            .withHoverEvent(
                                                    new HoverEvent.ShowText(
                                                            Component.literal(
                                                                    "Teleport to " + name
                                                                            + "\nIcon: "
                                                                            + home.getIcon()
                                                            )
                                                    )
                                            )
                            )
            );
        }

        player.sendSystemMessage(
                Component.literal(
                        "Homes: " + homes.size()
                                + "/" + HomeManager.MAX_HOMES
                )
        );

        player.sendSystemMessage(
                Component.literal(
                        "Change icons using /homeicon <home> <item>"
                )
        );
    }
}