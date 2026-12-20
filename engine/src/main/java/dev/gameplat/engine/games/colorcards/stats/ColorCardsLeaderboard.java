package dev.gameplat.engine.games.colorcards.stats;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.UUID;

/** 榜单只返回指定行数，个人名次始终按全部已参赛玩家计算。 */
public record ColorCardsLeaderboard(List<Entry> entries, ColorCardsStats personal, OptionalInt personalRank) {
    public record Entry(int rank, UUID player, String name, ColorCardsStats stats) {}

    public ColorCardsLeaderboard {
        entries = List.copyOf(entries);
    }

    // 胜场相同且非零时，场次越少胜率越高。零胜玩家胜率均为零，避免浮点取整影响并列。
    private static final Comparator<ColorCardsStats> SCORE = Comparator
            .comparingLong(ColorCardsStats::wins).reversed()
            .thenComparingLong(stats -> stats.wins() == 0 ? 0 : stats.games());

    public static ColorCardsLeaderboard query(Map<UUID, ColorCardsStats> totals, Map<UUID, String> names,
                                              UUID viewer, int limit) {
        Objects.requireNonNull(viewer);
        if (limit < 0) throw new IllegalArgumentException("Negative leaderboard limit");
        var players = totals.keySet().stream()
                .filter(id -> totals.get(id).games() > 0)
                .sorted(Comparator.comparing((UUID id) -> totals.get(id), SCORE)
                        .thenComparing(id -> displayName(names, id))
                        .thenComparing(Comparator.naturalOrder()))
                .toList();
        var entries = new ArrayList<Entry>();
        var personalRank = OptionalInt.empty();
        int rank = 0;
        for (int i = 0; i < players.size(); i++) {
            UUID id = players.get(i);
            var stats = totals.get(id);
            // 并列占用各自的位置，例如 1、1、3。姓名和 UUID 只决定展示顺序。
            if (i == 0 || SCORE.compare(stats, totals.get(players.get(i - 1))) != 0) rank = i + 1;
            if (viewer.equals(id)) personalRank = OptionalInt.of(rank);
            if (i < limit) entries.add(new Entry(rank, id, displayName(names, id), stats));
        }
        return new ColorCardsLeaderboard(entries, totals.getOrDefault(viewer, new ColorCardsStats(0, 0, 0)),
                personalRank);
    }

    private static String displayName(Map<UUID, String> names, UUID player) {
        String name = names.get(player);
        return name == null || name.isBlank() ? player.toString().substring(0, 8) : name;
    }
}
