package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static dev.gameplat.engine.games.colorcards.card.CardKind.NUMBER;
import static org.junit.Assert.*;

public class DeckBoundaryTest {
    private static final TabletopUpdate.Key KEY = new TabletopUpdate.Key(
            ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, new UUID(1, 0), new UUID(1, 1));
    private final FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

    @After
    public void release() {
        buf.release();
    }

    @Test
    public void privateCardsAndPublicCountsSupportBothDecks() {
        for (var deck : StandardDeck.values()) {
            int size = deck.contents().size();
            var update = personal(deck.contents(), size);
            update.encode(buf);
            assertEquals(update, ColorCardsUpdate.decode(buf));
            assertFalse(buf.isReadable());
            for (var packet : List.of(table(size - 15, 1, 7, true), table(0, size, 0, false),
                    table(size - 1, 1, 0, false), table(0, 1, size - 1, false))) {
                packet.encode(buf);
                assertEquals(packet, TabletopUpdate.decode(buf));
                assertFalse(buf.isReadable());
            }
        }
    }

    @Test
    public void rejectsOversizedFieldsAndOpeningWithUnknownTotal() {
        assertThrows(IllegalArgumentException.class, () -> table(108, 1, 7, true));
        var oversized = new ArrayList<>(StandardDeck.cards());
        oversized.add(oversized.get(0));
        for (var packet : List.of(personal(oversized, 1), personal(List.of(), 125))) {
            buf.clear();
            packet.encode(buf);
            assertThrows(IllegalArgumentException.class, () -> ColorCardsUpdate.decode(buf));
        }
        for (var packet : List.of(table(124, 1, 0, false), table(0, 125, 0, false), table(0, 1, 125, false))) {
            buf.clear();
            packet.encode(buf);
            assertThrows(IllegalArgumentException.class, () -> TabletopUpdate.decode(buf));
        }
    }

    private ColorCardsUpdate personal(List<Card> cards, int remaining) {
        var seats = List.of(new SeatEntry(1, new UUID(2, 1), "A", remaining),
                new SeatEntry(2, new UUID(2, 2), "B", 0));
        var view = new ColorCardsSnapshot(KEY.dimension(), KEY.center(), KEY.tableId(), KEY.roundId(), seats,
                Optional.empty(), Optional.of(new Personal(1, cards, Optional.empty())),
                Optional.empty(), 0, Optional.empty());
        return new ColorCardsUpdate(Optional.of(view), ColorCardsUpdate.Panel.KEEP);
    }

    private TabletopUpdate table(int stock, int discard, int count, boolean opening) {
        var view = new ColorCardsTabletop(KEY.tableId(), KEY.roundId(), ColorCardsTabletop.Phase.PLAYING,
                new PublicPiles(stock, discard, NUMBER, 7, RED, false),
                List.of(new Hand(1, 0, Optional.empty(), count), new Hand(2, 2, Optional.empty(), opening ? 7 : 0)),
                Optional.of(new PublicTurn(1, opening, true, 0, Optional.empty())));
        return new TabletopUpdate(1, KEY, Optional.of(view), List.of(), opening);
    }
}
