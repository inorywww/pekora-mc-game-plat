package dev.gameplat.engine.games.texasholdem.settlement;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 单池结果。资格和获奖席都从庄左开始排列，保留余数发放顺序。 */
public record Pot(int amount, List<Integer> eligible, Map<Integer, Integer> awards) {
    public Pot {
        eligible = List.copyOf(eligible);
        var ordered = new LinkedHashMap<Integer, Integer>();
        for (int seat : eligible) {
            if (awards.containsKey(seat)) ordered.put(seat, awards.get(seat));
        }
        if (amount <= 0 || new HashSet<>(eligible).size() != eligible.size()
                || ordered.size() != awards.size()
                || ordered.values().stream().anyMatch(value -> value == null || value <= 0)
                || ordered.values().stream().mapToLong(Integer::longValue).sum() != amount) {
            throw new IllegalArgumentException("Invalid pot distribution");
        }
        awards = Collections.unmodifiableMap(ordered);
    }
}
