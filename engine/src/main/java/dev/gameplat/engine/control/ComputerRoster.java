package dev.gameplat.engine.control;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 陪玩席号在开局时冻结。女仆离场只能原位转普通电脑，不能把混合局变成全真人局。 */
public record ComputerRoster(Map<Integer, ComputerAppearance> bySeat, Map<Integer, UUID> maids) {
    public static final ComputerRoster EMPTY = new ComputerRoster(Map.of());

    public ComputerRoster(Map<Integer, ComputerAppearance> bySeat) {
        this(bySeat, Map.of());
    }

    public ComputerRoster {
        bySeat = Map.copyOf(bySeat);
        maids = Map.copyOf(maids);
        if (bySeat.keySet().stream().anyMatch(seat -> seat < 0)
                || maids.keySet().stream().anyMatch(seat -> seat < 0)
                || !java.util.Collections.disjoint(bySeat.keySet(), maids.keySet())
                || new HashSet<>(maids.values()).size() != maids.size()
                || new HashSet<>(bySeat.values()).size() != bySeat.size()) {
            throw new IllegalArgumentException("Invalid companion seats, identities or appearances");
        }
    }

    public Set<Integer> controlledSeats() {
        var all = new HashSet<>(bySeat.keySet());
        all.addAll(maids.keySet());
        return Set.copyOf(all);
    }

    public boolean isComputer(int seat) {
        return bySeat.containsKey(seat) || maids.containsKey(seat);
    }

    public boolean ranked() {
        return bySeat.isEmpty() && maids.isEmpty();
    }

    public ComputerRoster replaceMaid(int seat, ComputerAppearance appearance) {
        var remaining = new HashMap<>(maids);
        if (remaining.remove(seat) == null) throw new IllegalArgumentException("No maid in seat");
        var next = new HashMap<>(bySeat);
        next.put(seat, appearance);
        return new ComputerRoster(next, remaining);
    }
}
