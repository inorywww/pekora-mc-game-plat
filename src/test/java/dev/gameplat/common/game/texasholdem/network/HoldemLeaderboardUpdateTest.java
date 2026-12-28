package dev.gameplat.common.game.texasholdem.network;

import dev.gameplat.common.game.texasholdem.network.HoldemLeaderboardUpdate.Board;
import dev.gameplat.common.game.texasholdem.network.HoldemLeaderboardUpdate.Row;
import dev.gameplat.engine.games.texasholdem.stats.HoldemLeaderboard.Entry;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class HoldemLeaderboardUpdateTest {
    private static UUID player(int id) {
        return new UUID(125, id);
    }

    private static HoldemLeaderboardUpdate roundTrip(HoldemLeaderboardUpdate packet) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            packet.encode(buf);
            var decoded = HoldemLeaderboardUpdate.decode(buf);
            assertEquals(packet, decoded);
            return decoded;
        } finally {
            buf.release();
        }
    }

    @Test
    public void tiesAreCutByRowAndOnlyTheViewerGetsTheirOwnResultBeyondTheCut() {
        var ranking = new ArrayList<Entry>();
        for (int i = 1; i <= 12; i++) {
            int rank = i == 2 ? 1 : i == 11 ? 10 : i;
            ranking.add(new Entry(rank, player(i), "Player" + i, i, 5 - rank));
        }
        var below = roundTrip(HoldemLeaderboardUpdate.from(4, player(11), ranking)).board().orElseThrow();
        assertEquals(10, below.rows().size());
        assertEquals(List.of(1, 1, 3, 4, 5, 6, 7, 8, 9, 10), below.rows().stream().map(Row::rank).toList());
        assertTrue(below.rows().stream().noneMatch(Row::self));
        assertEquals(new Row(10, "Player11", -5, 11, true), below.personal().orElseThrow());
        var above = roundTrip(HoldemLeaderboardUpdate.from(5, player(5), ranking)).board().orElseThrow();
        assertEquals(new Row(5, "Player5", 0, 5, true), above.rows().get(4));
        assertEquals(above.rows().get(4), above.personal().orElseThrow());
        var unknown = roundTrip(HoldemLeaderboardUpdate.from(6, player(13), ranking)).board().orElseThrow();
        assertEquals(below.rows(), unknown.rows());
        assertTrue(unknown.personal().isEmpty());
    }

    @Test
    public void wireOnlyCarriesSignedSummaryWithoutIdsAndDistinguishesNoRecordsFromFailure() {
        var ranking = List.of(new Entry(1, player(1), "甲", Long.MAX_VALUE, Long.MIN_VALUE));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            HoldemLeaderboardUpdate.from(7, player(2), ranking).encode(buf);
            assertEquals(7L, buf.readLong());
            assertTrue(buf.readBoolean());
            assertEquals(1, buf.readVarInt());
            assertEquals(1, buf.readVarInt());
            assertEquals("甲", buf.readUtf());
            assertEquals(Long.MIN_VALUE, buf.readLong());
            assertEquals(Long.MAX_VALUE, buf.readVarLong());
            assertFalse(buf.readBoolean());
            assertFalse(buf.readBoolean());
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
        assertTrue(roundTrip(HoldemLeaderboardUpdate.from(8, player(1), List.of())).board().isPresent());
        assertTrue(roundTrip(new HoldemLeaderboardUpdate(9, Optional.empty())).board().isEmpty());
    }

    @Test
    public void malformedCountsTrailingDataAndInvalidPersonalRowsAreRejected() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (int count : List.of(-1, 11)) {
                buf.writeLong(1L);
                buf.writeBoolean(true);
                buf.writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> HoldemLeaderboardUpdate.decode(buf));
            }
            new HoldemLeaderboardUpdate(2, Optional.empty()).encode(buf);
            buf.writeBoolean(true);
            assertThrows(IllegalArgumentException.class, () -> HoldemLeaderboardUpdate.decode(buf));
        } finally {
            buf.release();
        }
        assertThrows(IllegalArgumentException.class, () -> new Row(0, "甲", 0, 2, true));
        assertThrows(IllegalArgumentException.class, () -> new Row(1, " ", 0, 2, false));
        assertThrows(IllegalArgumentException.class, () -> new Row(1, "甲", 0, 0, false));
        var other = new Row(1, "甲", 20, 2, false);
        assertThrows(IllegalArgumentException.class, () -> new Board(List.of(other), Optional.of(other)));
    }
}
