package dev.gameplat.engine.registry;

import dev.gameplat.engine.GameId;
import java.util.Objects;

/** 人数范围由玩法定义。房间只统计实际参与者，空椅子不计入人数。 */
public record GameDefinition(GameId id, int minPlayers, int maxPlayers) {
    public GameDefinition {
        Objects.requireNonNull(id, "id");
        if (minPlayers < 1 || maxPlayers < minPlayers) {
            throw new IllegalArgumentException("Invalid player range for " + id.value()
                    + ": " + minPlayers + ".." + maxPlayers);
        }
    }

    public boolean supportsPlayerCount(int count) {
        return count >= minPlayers && count <= maxPlayers;
    }
}
