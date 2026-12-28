package dev.gameplat.common.game.doudizhu.network;

import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.common.game.colorcards.network.update.LeaderboardUpdate;
import dev.gameplat.engine.games.doudizhu.stats.DoudizhuLeaderboard.Entry;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.Assert.*;

public class PokerLeaderboardUpdateTest {
    private static final UUID VIEWER = new UUID(1, 12);
    private static final List<Entry> RANKING = IntStream.rangeClosed(1, 12)
            .mapToObj(i -> new Entry(i, new UUID(1, i), "牌友" + i, 30, 16, 5 - i)).toList();

    @After
    public void close() { ClientLeaderboard.clear(); }

    private static PokerLeaderboardUpdate roundTrip(PokerLeaderboardUpdate update) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            update.encode(buf);
            var decoded = PokerLeaderboardUpdate.decode(buf);
            assertEquals(update, decoded);
            assertEquals(0, buf.readableBytes());
            return decoded;
        } finally {
            buf.release();
        }
    }

    @Test
    public void includesNegativePersonalScoreOutsideTopTenWithoutExposingOtherRows() {
        var board = roundTrip(PokerLeaderboardUpdate.from(1, VIEWER, RANKING)).board().orElseThrow();
        assertEquals(10, board.rows().size());
        assertTrue(board.rows().stream().noneMatch(PokerLeaderboardUpdate.Row::self));
        assertEquals(-5, board.rows().get(9).points());
        var personal = board.personal().orElseThrow();
        assertEquals(12, personal.rank());
        assertEquals(-7, personal.points());
        assertEquals("牌友12", personal.name());
        assertTrue(personal.self());
    }

    @Test
    public void switchingGamesAndClosingIgnoreStaleOrWrongChannelResponses() {
        long old = ClientLeaderboard.begin(Doudizhu.GAME.id()).sequence();
        long colors = ClientLeaderboard.begin(ColorCards.GAME.id()).sequence();
        ClientLeaderboard.receivePoker(PokerLeaderboardUpdate.from(old, VIEWER, RANKING));
        assertTrue(ClientLeaderboard.loading());
        assertTrue(ClientLeaderboard.ranking().isEmpty());
        long next = ClientLeaderboard.begin(Doudizhu.GAME.id()).sequence();
        ClientLeaderboard.receive(new LeaderboardUpdate(colors, Optional.empty()));
        ClientLeaderboard.receive(new LeaderboardUpdate(next, Optional.empty()));
        ClientLeaderboard.receivePoker(PokerLeaderboardUpdate.from(old, VIEWER, RANKING));
        assertTrue(ClientLeaderboard.loading());
        ClientLeaderboard.receivePoker(roundTrip(PokerLeaderboardUpdate.from(next, VIEWER, List.of())));
        assertTrue(ClientLeaderboard.ranking().orElseThrow().rows().isEmpty());
        assertFalse(ClientLeaderboard.loading());
        long request = ClientLeaderboard.begin(Doudizhu.GAME.id()).sequence();
        ClientLeaderboard.clear();
        ClientLeaderboard.receivePoker(PokerLeaderboardUpdate.from(request, VIEWER, RANKING));
        assertTrue(ClientLeaderboard.ranking().isEmpty());
    }

    @Test
    public void failureAndBadLengthAreNotAnEmptyLeaderboard() {
        assertTrue(roundTrip(new PokerLeaderboardUpdate(3, Optional.empty())).board().isEmpty());
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeLong(1);
            buf.writeBoolean(true);
            buf.writeVarInt(11);
            assertThrows(IllegalArgumentException.class, () -> PokerLeaderboardUpdate.decode(buf));
        } finally {
            buf.release();
        }
    }
}
