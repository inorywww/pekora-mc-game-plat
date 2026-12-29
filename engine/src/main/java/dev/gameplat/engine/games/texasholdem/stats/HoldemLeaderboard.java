package dev.gameplat.engine.games.texasholdem.stats;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class HoldemLeaderboard {
    public record Entry(int rank, UUID player, String name, long games, long net) {}

    private HoldemLeaderboard() {}

    public static List<Entry> query(Map<UUID, HoldemStats> totals, Map<UUID, String> names) {
        var players = totals.keySet().stream()
                .filter(id -> totals.get(id).games() > 0)
                .sorted(Comparator.comparingLong((UUID id) -> totals.get(id).net()).reversed()
                        .thenComparing(id -> name(names, id)).thenComparing(Comparator.naturalOrder()))
                .toList();
        var entries = new ArrayList<Entry>();
        int rank = 0;
        for (UUID id : players) {
            var stats = totals.get(id);
            // 场数、姓名和 UUID 都不破同分，1、1 之后是 3。
            int i = entries.size();
            if (i == 0 || entries.get(i - 1).net() != stats.net()) rank = i + 1;
            entries.add(new Entry(rank, id, name(names, id), stats.games(), stats.net()));
        }
        return List.copyOf(entries);
    }

    private static String name(Map<UUID, String> names, UUID player) {
        String name = names.get(player);
        return name == null || name.isBlank() ? player.toString().substring(0, 8) : name;
    }
}
