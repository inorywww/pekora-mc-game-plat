package dev.gameplat.engine;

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

    /** 先数出可用实椅，再按玩法限额截断。能否开局仍须检查最低人数。 */
    public int playerLimitForChairs(int availableChairs) {
        return Math.min(maxPlayers, availableChairs);
    }

    public boolean supportsPlayerCount(int count) {
        return count >= minPlayers && count <= maxPlayers;
    }
}
