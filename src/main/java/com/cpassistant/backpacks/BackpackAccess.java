package com.cpassistant.backpacks;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BackpackAccess {

    private static final Map<String, UUID> OPEN_BACKPACKS =
            new HashMap<>();

    private BackpackAccess() {}

    public static synchronized boolean acquire(
            String backpackId,
            UUID playerId
    ) {
        if (backpackId == null || playerId == null) {
            return false;
        }

        UUID current = OPEN_BACKPACKS.get(backpackId);

        if (current != null) {
            return false;
        }

        OPEN_BACKPACKS.put(backpackId, playerId);

        return true;
    }

    public static synchronized boolean isOwner(
            String backpackId,
            UUID playerId
    ) {
        return playerId != null
                && playerId.equals(
                        OPEN_BACKPACKS.get(backpackId)
                );
    }

    public static synchronized void release(
            String backpackId,
            UUID playerId
    ) {
        if (isOwner(backpackId, playerId)) {
            OPEN_BACKPACKS.remove(backpackId);
        }
    }

    public static synchronized void releaseAll(
            UUID playerId
    ) {
        OPEN_BACKPACKS.entrySet().removeIf(
                entry -> entry.getValue().equals(playerId)
        );
    }
}