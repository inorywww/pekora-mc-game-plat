package dev.gameplat.engine.stats;

import dev.gameplat.engine.GameId;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiFunction;

/** 每个世界的每款游戏共用一份账本，由服务端主线程调用。结果和累计值均须不可变。 */
public final class MatchLedger<R, S> {
    public enum Status { APPLIED, DUPLICATE, CONFLICT }

    private final GameId gameId;
    private final S initial;
    private final BiFunction<S, R, S> accumulate;
    private final Map<UUID, Map<UUID, R>> recorded = new HashMap<>();
    private final Map<UUID, S> totals = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();

    public MatchLedger(GameId gameId, S initial, BiFunction<S, R, S> accumulate) {
        this.gameId = Objects.requireNonNull(gameId);
        this.initial = Objects.requireNonNull(initial);
        this.accumulate = Objects.requireNonNull(accumulate);
    }

    public Status submit(MatchRecord<R> record, Map<UUID, String> playerNames) {
        if (!gameId.equals(record.gameId())) throw new IllegalArgumentException("Wrong game for ledger");
        Objects.requireNonNull(playerNames);
        var previous = recorded.get(record.settlementId());
        if (previous != null) {
            // 名字不参与去重，重送旧结算也不能把显示名改回去。
            return previous.equals(record.results()) ? Status.DUPLICATE : Status.CONFLICT;
        }

        // 先算完本局所有人，避免某席累计失败时只记入部分玩家。
        Map<UUID, S> updates = new HashMap<>();
        Map<UUID, String> nameUpdates = new HashMap<>();
        record.results().forEach((player, result) -> {
            updates.put(player, Objects.requireNonNull(accumulate.apply(totalsFor(player), result)));
            String name = playerNames.get(player);
            if (name != null && !name.isBlank()) nameUpdates.put(player, name);
        });
        totals.putAll(updates);
        names.putAll(nameUpdates);
        recorded.put(record.settlementId(), record.results());
        return Status.APPLIED;
    }

    public S totalsFor(UUID player) {
        return totals.getOrDefault(player, initial);
    }

    public Map<UUID, Map<UUID, R>> recorded() {
        return Map.copyOf(recorded);
    }

    public Map<UUID, S> totals() {
        return Map.copyOf(totals);
    }

    public Map<UUID, String> names() {
        return Map.copyOf(names);
    }
}
