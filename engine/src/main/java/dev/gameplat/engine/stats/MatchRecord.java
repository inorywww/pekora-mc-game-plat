package dev.gameplat.engine.stats;

import dev.gameplat.engine.GameId;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** 一次正式结算的不可变快照。各游戏提供自己的不可变个人结果类型。 */
public record MatchRecord<R>(GameId gameId, UUID settlementId, Map<UUID, R> results) {
    public MatchRecord {
        Objects.requireNonNull(gameId, "gameId");
        Objects.requireNonNull(settlementId, "settlementId");
        results = Map.copyOf(results);
    }
}
