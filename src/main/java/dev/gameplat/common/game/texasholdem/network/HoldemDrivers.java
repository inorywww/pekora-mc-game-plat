package dev.gameplat.common.game.texasholdem.network;

import dev.gameplat.engine.control.ComputerAppearance;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** 逻辑席位上的当前身份与到座状态。仅个人包有女仆实体标识，头像不能按名字猜测身份。 */
public record HoldemDrivers(Map<Integer, ComputerAppearance> computers, Set<Integer> maids,
                            Map<Integer, UUID> maidIds, Set<Integer> managed,
                            Set<Integer> absent, Set<Integer> missingChairs) {
    public static final HoldemDrivers EMPTY = new HoldemDrivers(Map.of(), Set.of(), Map.of(),
            Set.of(), Set.of(), Set.of());

    public HoldemDrivers {
        computers = Map.copyOf(computers);
        maids = Set.copyOf(maids);
        maidIds = Map.copyOf(maidIds);
        managed = Set.copyOf(managed);
        absent = Set.copyOf(absent);
        missingChairs = Set.copyOf(missingChairs);
        if (!maids.containsAll(maidIds.keySet()) || new HashSet<>(maidIds.values()).size() != maidIds.size()
                || new HashSet<>(computers.values()).size() != computers.size()
                || !Collections.disjoint(computers.keySet(), maids)
                || !Collections.disjoint(computers.keySet(), managed) || !Collections.disjoint(maids, managed)) {
            throw new IllegalArgumentException("Conflicting seat drivers");
        }
    }

    void validate(Set<Integer> seats, int self) {
        if (!seats.containsAll(computers.keySet()) || !seats.containsAll(maids) || !seats.containsAll(managed)
                || !seats.containsAll(absent) || !seats.containsAll(missingChairs)
                || self < 0 && !maidIds.isEmpty() || computers.containsKey(self) || maids.contains(self)
                || managed.contains(self)) {
            throw new IllegalArgumentException("Invalid driver projection");
        }
    }

    public Optional<UUID> maidId(int seat) {
        if (absent.contains(seat) || missingChairs.contains(seat)) return Optional.empty();
        return Optional.ofNullable(maidIds.get(seat));
    }
}
