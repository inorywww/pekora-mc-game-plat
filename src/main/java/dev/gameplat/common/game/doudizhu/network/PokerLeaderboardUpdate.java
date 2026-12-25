package dev.gameplat.common.game.doudizhu.network;

import dev.gameplat.engine.games.doudizhu.stats.DoudizhuLeaderboard.Entry;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 只下发前十行与本人的统计，不暴露账本、其他玩家的 UUID 或逐局明细。 */
public record PokerLeaderboardUpdate(long sequence, Optional<Board> board) {
    public static final int LIMIT = 10;
    private static final int NAME_LIMIT = 64;

    public record Row(int rank, String name, long points, long games, long wins, boolean self) {
        public Row {
            if (rank < 1 || name.isBlank() || name.length() > NAME_LIMIT || games < 1 || wins < 0 || wins > games) {
                throw new IllegalArgumentException("Invalid poker ranking");
            }
        }

        private static Row of(Entry entry, UUID viewer) {
            return new Row(entry.rank(), entry.name(), entry.points(), entry.games(), entry.wins(),
                    entry.player().equals(viewer));
        }

        private void write(FriendlyByteBuf out) {
            out.writeVarInt(rank);
            out.writeUtf(name, NAME_LIMIT);
            out.writeLong(points);
            out.writeVarLong(games);
            out.writeVarLong(wins);
            out.writeBoolean(self);
        }

        private static Row read(FriendlyByteBuf in) {
            return new Row(in.readVarInt(), in.readUtf(NAME_LIMIT), in.readLong(),
                    in.readVarLong(), in.readVarLong(), in.readBoolean());
        }
    }

    public record Board(List<Row> rows, Optional<Row> personal) {
        public Board {
            rows = List.copyOf(rows);
            if (rows.size() > LIMIT || rows.stream().anyMatch(r -> r.rank() > LIMIT)
                    || personal.filter(r -> !r.self()).isPresent()) {
                throw new IllegalArgumentException("Invalid poker leaderboard");
            }
        }
    }

    public static PokerLeaderboardUpdate from(long sequence, UUID viewer, List<Entry> ranking) {
        var rows = ranking.stream().limit(LIMIT).map(e -> Row.of(e, viewer)).toList();
        var own = ranking.stream().filter(e -> e.player().equals(viewer)).findFirst().map(e -> Row.of(e, viewer));
        return new PokerLeaderboardUpdate(sequence, Optional.of(new Board(rows, own)));
    }

    public void encode(FriendlyByteBuf out) {
        out.writeLong(sequence);
        out.writeBoolean(board.isPresent());
        board.ifPresent(value -> {
            out.writeVarInt(value.rows().size());
            value.rows().forEach(r -> r.write(out));
            out.writeBoolean(value.personal().isPresent());
            value.personal().ifPresent(r -> r.write(out));
        });
    }

    public static PokerLeaderboardUpdate decode(FriendlyByteBuf in) {
        long sequence = in.readLong();
        if (!in.readBoolean()) return new PokerLeaderboardUpdate(sequence, Optional.empty());
        int count = in.readVarInt();
        if (count < 0 || count > LIMIT) throw new IllegalArgumentException("Invalid poker leaderboard length");
        var rows = new ArrayList<Row>(count);
        for (int i = 0; i < count; i++) rows.add(Row.read(in));
        var board = new Board(rows, in.readBoolean() ? Optional.of(Row.read(in)) : Optional.empty());
        return new PokerLeaderboardUpdate(sequence, Optional.of(board));
    }
}
