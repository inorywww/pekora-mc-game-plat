package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.engine.games.colorcards.stats.ColorCardsLeaderboard;
import dev.gameplat.engine.games.colorcards.stats.ColorCardsStats;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/** 空响应表示暂时无法读取账本，与正常的空榜区分。 */
public record LeaderboardUpdate(long sequence, Optional<Board> board) {
    public static final int LIMIT = 10;
    private static final int NAME_LIMIT = 64;

    public record Row(int rank, String name, long wins, long games, boolean self) {
        public Row {
            if (rank < 1 || rank > LIMIT || games <= 0 || wins < 0 || wins > games
                    || name.isBlank() || name.length() > NAME_LIMIT) {
                throw new IllegalArgumentException("Invalid leaderboard row");
            }
        }
    }

    public record Board(List<Row> rows, ColorCardsStats personal, OptionalInt personalRank) {
        public Board {
            if (rows.size() > LIMIT || personalRank.orElse(1) < 1
                    || personalRank.isPresent() != (personal.games() > 0)) {
                throw new IllegalArgumentException("Invalid leaderboard");
            }
            rows = List.copyOf(rows);
        }
    }

    public static LeaderboardUpdate from(long sequence, UUID viewer, ColorCardsLeaderboard result) {
        var rows = result.entries().stream().limit(LIMIT)
                .map(e -> new Row(e.rank(), e.name(), e.stats().wins(), e.stats().games(), viewer.equals(e.player())))
                .toList();
        return new LeaderboardUpdate(sequence, Optional.of(new Board(rows, result.personal(), result.personalRank())));
    }

    public void encode(FriendlyByteBuf out) {
        out.writeLong(sequence);
        out.writeBoolean(board.isPresent());
        if (board.isEmpty()) return;
        var value = board.get();
        out.writeVarInt(value.rows().size());
        for (var row : value.rows()) {
            out.writeVarInt(row.rank());
            out.writeUtf(row.name(), NAME_LIMIT);
            out.writeVarLong(row.wins());
            out.writeVarLong(row.games());
            out.writeBoolean(row.self());
        }
        out.writeVarLong(value.personal().wins());
        out.writeVarLong(value.personal().losses());
        out.writeVarLong(value.personal().draws());
        out.writeVarInt(value.personalRank().orElse(0));
    }

    public static LeaderboardUpdate decode(FriendlyByteBuf in) {
        long sequence = in.readLong();
        if (!in.readBoolean()) return new LeaderboardUpdate(sequence, Optional.empty());
        int count = in.readVarInt();
        if (count < 0 || count > LIMIT) throw new IllegalArgumentException("Invalid leaderboard length");
        var rows = new ArrayList<Row>(count);
        for (int i = 0; i < count; i++) {
            rows.add(new Row(in.readVarInt(), in.readUtf(NAME_LIMIT), in.readVarLong(),
                    in.readVarLong(), in.readBoolean()));
        }
        var stats = new ColorCardsStats(in.readVarLong(), in.readVarLong(), in.readVarLong());
        int rank = in.readVarInt();
        return new LeaderboardUpdate(sequence, Optional.of(new Board(rows, stats,
                rank == 0 ? OptionalInt.empty() : OptionalInt.of(rank))));
    }
}
