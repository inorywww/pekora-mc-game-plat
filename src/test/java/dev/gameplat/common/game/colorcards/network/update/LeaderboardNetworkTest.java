package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.common.network.LeaderboardRequest;
import dev.gameplat.engine.games.colorcards.stats.ColorCardsLeaderboard;
import dev.gameplat.engine.games.colorcards.stats.ColorCardsStats;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.After;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class LeaderboardNetworkTest {
    private static final UUID VIEWER = new UUID(0, 12);
    private final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());

    @After
    public void cleanup() {
        buffer.release();
        ClientLeaderboard.clear();
    }

    @Test
    public void requestCarriesOnlySequence() {
        var request = ClientLeaderboard.begin(ColorCards.GAME.id());
        request.encode(buffer);
        assertEquals(Long.BYTES, buffer.readableBytes());
        assertEquals(request, LeaderboardRequest.decode(buffer));
        request.encode(buffer);
        buffer.writeUUID(VIEWER);
        assertThrows(IllegalArgumentException.class, () -> LeaderboardRequest.decode(buffer));
    }

    @Test
    public void roundTripLimitsPublicRowsAndKeepsPersonalStatsOutsideTopTen() {
        var totals = new HashMap<UUID, ColorCardsStats>();
        for (int i = 1; i <= 12; i++) totals.put(new UUID(0, i), new ColorCardsStats(13 - i, 1, 2));
        var first = new UUID(0, 1);
        var names = Map.of(first, "同名", VIEWER, "同名");
        var update = LeaderboardUpdate.from(7, VIEWER, ColorCardsLeaderboard.query(totals, names, VIEWER, 12));
        update.encode(buffer);
        var decoded = LeaderboardUpdate.decode(buffer);
        assertEquals(update, decoded);
        assertFalse(buffer.isReadable());
        var board = decoded.board().orElseThrow();
        assertEquals(10, board.rows().size());
        assertEquals(12, board.personalRank().orElseThrow());
        assertEquals(totals.get(VIEWER), board.personal());
        assertTrue(board.rows().stream().noneMatch(LeaderboardUpdate.Row::self));
        var other = LeaderboardUpdate.from(8, first, ColorCardsLeaderboard.query(totals, names, first, 10));
        assertTrue(other.board().orElseThrow().rows().get(0).self());
        assertEquals(totals.get(first), other.board().orElseThrow().personal());
    }

    @Test
    public void rejectsInvalidCountsBeforeReadingRows() {
        for (int size : new int[]{-1, 11}) {
            buffer.clear();
            buffer.writeLong(1);
            buffer.writeBoolean(true);
            buffer.writeVarInt(size);
            assertThrows(IllegalArgumentException.class, () -> LeaderboardUpdate.decode(buffer));
        }
    }

    @Test
    public void oldResponsesCannotRestoreClearedWorldOrOverwriteNewerRequests() {
        var empty = ColorCardsLeaderboard.query(Map.of(), Map.of(), VIEWER, 10);
        var old = LeaderboardUpdate.from(ClientLeaderboard.begin(ColorCards.GAME.id()).sequence(), VIEWER, empty);
        ClientLeaderboard.clear();
        ClientLeaderboard.receive(old);
        assertTrue(ClientLeaderboard.current().isEmpty());
        var next = ClientLeaderboard.begin(ColorCards.GAME.id());
        ClientLeaderboard.receive(old);
        assertTrue(ClientLeaderboard.loading());
        LeaderboardUpdate.from(next.sequence(), VIEWER, empty).encode(buffer);
        ClientLeaderboard.receive(LeaderboardUpdate.decode(buffer));
        assertTrue(ClientLeaderboard.current().orElseThrow().rows().isEmpty());
        ClientLeaderboard.clear();
        assertTrue(ClientLeaderboard.current().isEmpty());
        var failed = new LeaderboardUpdate(ClientLeaderboard.begin(ColorCards.GAME.id()).sequence(), Optional.empty());
        failed.encode(buffer);
        ClientLeaderboard.receive(LeaderboardUpdate.decode(buffer));
        assertFalse(ClientLeaderboard.loading());
        assertTrue(ClientLeaderboard.current().isEmpty());
    }
}
