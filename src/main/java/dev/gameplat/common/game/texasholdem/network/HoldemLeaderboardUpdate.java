package dev.gameplat.common.game.texasholdem.network;

import dev.gameplat.engine.games.texasholdem.stats.HoldemLeaderboard.Entry;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 仅下发十行公开汇总和本人条目。并列时按行数截断，不能用名次判断本人是否已在前十行。 */
public record HoldemLeaderboardUpdate(long sequence, Optional<Board> board) {
    public static final int LIMIT = 10;
    private static final int NAME_LIMIT = 64;

    public record Row(int rank, String name, long net, long games, boolean self) {
        public Row {
            if (rank < 1 || name.isBlank() || name.length() > NAME_LIMIT || games < 1) {
                throw new IllegalArgumentException("Invalid Holdem ranking");
            }
        }

        private static Row of(Entry entry, UUID viewer) {
            return new Row(entry.rank(), entry.name(), entry.net(), entry.games(), entry.player().equals(viewer));
        }

        private void write(FriendlyByteBuf out) {
            out.writeVarInt(rank);
            out.writeUtf(name, NAME_LIMIT);
            out.writeLong(net);
            out.writeVarLong(games);
            out.writeBoolean(self);
        }

        private static Row read(FriendlyByteBuf in) {
            return new Row(in.readVarInt(), in.readUtf(NAME_LIMIT), in.readLong(), in.readVarLong(), in.readBoolean());
        }
    }

    public record Board(List<Row> rows, Optional<Row> personal) {
        public Board {
            rows = List.copyOf(rows);
            if (rows.size() > LIMIT || rows.stream().anyMatch(row -> row.rank() > LIMIT)
                    || personal.filter(row -> !row.self()).isPresent()) {
                throw new IllegalArgumentException("Invalid Holdem leaderboard");
            }
        }
    }

    public static HoldemLeaderboardUpdate from(long sequence, UUID viewer, List<Entry> ranking) {
        var rows = ranking.stream().limit(LIMIT).map(e -> Row.of(e, viewer)).toList();
        var own = ranking.stream().filter(e -> e.player().equals(viewer)).findFirst().map(e -> Row.of(e, viewer));
        return new HoldemLeaderboardUpdate(sequence, Optional.of(new Board(rows, own)));
    }

    public void encode(FriendlyByteBuf out) {
        out.writeLong(sequence);
        out.writeOptional(board, (buf, value) -> {
            buf.writeCollection(value.rows(), (target, row) -> row.write(target));
            buf.writeOptional(value.personal(), (target, row) -> row.write(target));
        });
    }

    public static HoldemLeaderboardUpdate decode(FriendlyByteBuf in) {
        long sequence = in.readLong();
        var board = in.readOptional(buf -> {
            int count = buf.readVarInt();
            if (count < 0 || count > LIMIT) throw new IllegalArgumentException("Invalid Holdem leaderboard length");
            var rows = new ArrayList<Row>(count);
            for (int i = 0; i < count; i++) rows.add(Row.read(buf));
            return new Board(rows, buf.readOptional(Row::read));
        });
        if (in.isReadable()) throw new IllegalArgumentException("Trailing Holdem leaderboard data");
        return new HoldemLeaderboardUpdate(sequence, board);
    }
}
