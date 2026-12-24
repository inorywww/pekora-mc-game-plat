package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import org.junit.Test;

import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static org.junit.Assert.*;

public class RingBadgeTest {
    private static final UUID A = new UUID(1, 1);

    private static RingBadge badge(int count, int actor, int power) {
        var table = new Table(new Card(RED, CardKind.NUMBER, 1, 1), new TableColors(RED, RED),
                0, actor, false, 4, power, false, 5000, false, new PublicTimer(3, 15000));
        return RingBadge.from(new SeatEntry(8, A, "A", count), table, Optional.of(A));
    }

    @Test
    public void staleAnnouncementDoesNotSurviveDrawingCards() {
        assertFalse(badge(10, 3, 0).single());
        assertTrue(badge(1, 8, 0).single());
        assertTrue(badge(1, 8, 0).fresh());
        assertFalse(badge(3, 8, 0).single());
        assertFalse(badge(3, 8, 0).fresh());
        assertEquals(124, badge(124, 8, 0).count());
    }

    @Test
    public void lightningFollowsActingSeatAndCanCoexistWithGold() {
        assertFalse(badge(1, 3, 2).lightning());
        assertTrue(badge(1, 8, 3).lightning());
        assertTrue(badge(1, 8, 3).single());
        assertFalse(badge(1, 3, 4).lightning());
        assertFalse(badge(1, 8, 0).lightning());
    }
}
