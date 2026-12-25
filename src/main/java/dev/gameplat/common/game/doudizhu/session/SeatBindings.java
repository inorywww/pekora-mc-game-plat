package dev.gameplat.common.game.doudizhu.session;

import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 当前绑定可以空缺，历史绑定必须覆盖所有席位，且同一玩家只能出现于一个逻辑席。 */
public record SeatBindings(Map<Integer, Integer> chairs, Map<Integer, UUID> operators,
                           Map<UUID, Integer> history, Map<UUID, String> names) {
    static final int NAME_LIMIT = 64;

    public SeatBindings {
        chairs = Map.copyOf(chairs);
        operators = Map.copyOf(operators);
        history = Map.copyOf(history);
        names = Map.copyOf(names);
        // 同步包的 UTF 字符串上限为 64，坏档应在加载时拦截。
        if (names.values().stream().anyMatch(name -> name.length() > NAME_LIMIT)) {
            throw new IllegalArgumentException("Player name exceeds network limit");
        }
        if (!chairs.keySet().containsAll(history.values()) || !history.values().containsAll(chairs.keySet())
                || !history.keySet().containsAll(names.keySet())) {
            throw new IllegalArgumentException("Inconsistent seat history");
        }
        for (var entry : operators.entrySet()) {
            if (!entry.getKey().equals(history.get(entry.getValue()))) {
                throw new IllegalArgumentException("Operator conflicts with historical seat");
            }
        }
    }

    DoudizhuSeats order() {
        // 空席只需借用同席历史身份重建固定顺序。实际操作权只从 operators 读取。
        var identities = new HashMap<>(operators);
        history.forEach((player, seat) -> identities.putIfAbsent(seat, player));
        var members = new ArrayList<Member>();
        chairs.forEach((seat, chair) -> members.add(new Member(identities.get(seat), chair, seat)));
        return new DoudizhuSeats(members);
    }
}
