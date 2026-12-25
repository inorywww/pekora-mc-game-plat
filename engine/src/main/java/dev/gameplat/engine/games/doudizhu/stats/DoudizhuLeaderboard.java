package dev.gameplat.engine.games.doudizhu.stats;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class DoudizhuLeaderboard {
    public record Entry(int rank, UUID player, String name, long games, long wins, long points) {}

    private DoudizhuLeaderboard() {}

    private static final Comparator<DoudizhuStats> SCORE = Comparator
            .comparingLong(DoudizhuStats::points).reversed()
            // 用交叉乘积比较真实胜率，避免显示取整造成误判和长整型乘法溢出。
            .thenComparing((a, b) -> BigInteger.valueOf(b.wins()).multiply(BigInteger.valueOf(a.games()))
                    .compareTo(BigInteger.valueOf(a.wins()).multiply(BigInteger.valueOf(b.games()))));

    public static List<Entry> query(Map<UUID, DoudizhuStats> totals, Map<UUID, String> names) {
        var players = totals.keySet().stream()
                .filter(id -> totals.get(id).games() > 0)
                .sorted(Comparator.comparing((UUID id) -> totals.get(id), SCORE)
                        .thenComparing(id -> displayName(names, id))
                        .thenComparing(Comparator.naturalOrder()))
                .toList();
        var entries = new ArrayList<Entry>();
        int rank = 0;
        for (int i = 0; i < players.size(); i++) {
            UUID id = players.get(i);
            var stats = totals.get(id);
            // 姓名与 UUID 只决定展示顺序，并列名次沿用平台的 1、1、3。
            if (i == 0 || SCORE.compare(stats, totals.get(players.get(i - 1))) != 0) rank = i + 1;
            entries.add(new Entry(rank, id, displayName(names, id), stats.games(), stats.wins(), stats.points()));
        }
        return List.copyOf(entries);
    }

    private static String displayName(Map<UUID, String> names, UUID player) {
        String name = names.get(player);
        return name == null || name.isBlank() ? player.toString().substring(0, 8) : name;
    }
}
