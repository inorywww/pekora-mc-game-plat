package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class PublicPilesTest {
    @Test
    public void rejectsUnrenderableOrContradictoryTopColors() {
        assertThrows(IllegalArgumentException.class, () -> new PublicPiles(107, 1, CardKind.NUMBER, 7, NONE, false));
        assertThrows(IllegalArgumentException.class, () -> new PublicPiles(107, 1, CardKind.SKIP, -1, NONE, false));
        assertThrows(IllegalArgumentException.class, () -> new PublicPiles(107, 1, CardKind.WILD, -1, RED, true));
        assertThrows(IllegalArgumentException.class, () -> new PublicPiles(107, 1, CardKind.SHIELD, -1, NONE, true));
    }

    @Test
    public void wildShowsOnlyConfirmedColorAndRetainsSymbol() {
        for (String wild : List.of("none/wild/1", "none/wild_draw_four/1")) {
            var round = start(List.of(A, B), List.of(wild, "blue/2/1", "red/3/1", "none/shield/1"));
            var opening = RoundViews.piles(round);
            assertEquals(new PublicPiles(107, 1, CardKind.NUMBER, 9, RED, false), opening);
            play(round, A, wild);
            var pending = RoundViews.piles(round);
            assertTrue(pending.awaitingColor());
            assertEquals(NONE, pending.faceColor());
            assertEquals(2, pending.discardSize());
            round.chooseColor(A.playerId(), round.current().orElseThrow(), BLUE);
            var confirmed = RoundViews.piles(round);
            assertFalse(confirmed.awaitingColor());
            assertEquals(BLUE, confirmed.faceColor());
            assertEquals(pending.kind(), confirmed.kind());
            assertEquals(NONE, round.top().color());
        }
    }

    @Test
    public void shieldUsesEffectiveColorAndLightningStaysOutsideThePile() {
        var defense = start(List.of(A, B), List.of("red/draw_two/1", "none/shield/1"));
        play(defense, A, "red/draw_two/1");
        play(defense, B, "none/shield/1");
        assertEquals(CardKind.SHIELD, RoundViews.piles(defense).kind());
        assertEquals(RED, RoundViews.piles(defense).faceColor());

        var active = start(List.of(A, B), List.of("none/shield/1"));
        play(active, A, "none/shield/1");
        assertEquals(NONE, RoundViews.piles(active).faceColor());

        var lightning = scripted(List.of(A, B), List.of("none/lightning/1"), "red/9/1", List.of(BLUE));
        var opening = RoundViews.piles(lightning);
        play(lightning, A, "none/lightning/1");
        assertTrue(lightning.lightningPower() > 0);
        var visible = RoundViews.piles(lightning);
        assertEquals(CardKind.LIGHTNING, visible.kind());
        assertEquals(NONE, visible.faceColor());
        assertEquals(opening.discardSize(), visible.discardSize());
        assertEquals("red/9/1", lightning.top().id());
        lightning.verifyOwnership();
    }

    @Test
    public void lightningAndItsDefenseDoNotRestoreThePreviousWildColor() {
        var round = scripted(List.of(A, B), List.of("none/wild/1", "none/lightning/1",
                "none/shield/1", "blue/2/1", "red/3/1"), "red/9/1", List.of(BLUE));
        play(round, A, "none/wild/1");
        round.chooseColor(A.playerId(), round.current().orElseThrow(), BLUE);
        play(round, B, "none/lightning/1");
        assertTrue(round.awaitingLightning());
        assertEquals(CardKind.LIGHTNING, RoundViews.piles(round).kind());
        play(round, A, "none/shield/1");
        assertEquals(0, round.lightningPower());
        assertEquals(NONE, RoundViews.piles(round).faceColor());
        assertEquals(BLUE, round.colors().lightning());
        assertEquals("none/wild/1", round.top().id());
        play(round, A, "red/3/1");
        assertEquals(RED, RoundViews.piles(round).faceColor());
        round.verifyOwnership();
    }

    @Test
    public void recycledWildReturnsToHandWithoutItsDisplayColor() {
        var round = start(List.of(A, B), List.of("none/wild/1", "blue/2/1", "none/shield/1", "none/shield/2"));
        play(round, A, "none/wild/1");
        round.chooseColor(A.playerId(), round.current().orElseThrow(), BLUE);
        assertEquals(BLUE, RoundViews.piles(round).faceColor());
        play(round, B, "blue/2/1");
        for (int i = 0; i < 109; i++) {
            var actor = i % 2 == 0 ? A : B;
            assertEquals(ColorCardsRound.Result.KEPT, round.draw(actor.playerId(), round.current().orElseThrow()));
        }
        var recovered = List.of(A, B).stream().flatMap(player -> round.hand(player.seatId()).stream())
                .filter(card -> card.id().equals("none/wild/1")).findFirst().orElseThrow();
        assertEquals(NONE, recovered.color());
        assertEquals(new PublicPiles(0, 1, CardKind.NUMBER, 2, BLUE, false), RoundViews.piles(round));
        round.verifyOwnership();
    }

    @Test
    public void recycleLeavesTheTopOnTheTableAndMovesOnlyOlderDiscards() {
        var round = start(List.of(A, B), List.of("red/1/1", "red/2/1", "none/shield/1", "none/shield/2"));
        play(round, A, "red/1/1");
        play(round, B, "red/2/1");
        // 两人都留有护盾，每次主动摸牌后均能稳定进入下家决策。
        for (int i = 0; i < 107; i++) {
            var actor = i % 2 == 0 ? A : B;
            assertEquals(ColorCardsRound.Result.KEPT, round.draw(actor.playerId(), round.current().orElseThrow()));
        }
        assertEquals(new PublicPiles(0, 3, CardKind.NUMBER, 2, RED, false), RoundViews.piles(round));
        assertEquals(ColorCardsRound.Result.KEPT, round.draw(B.playerId(), round.current().orElseThrow()));
        assertEquals(new PublicPiles(1, 1, CardKind.NUMBER, 2, RED, false), RoundViews.piles(round));
        round.verifyOwnership();
    }
}
