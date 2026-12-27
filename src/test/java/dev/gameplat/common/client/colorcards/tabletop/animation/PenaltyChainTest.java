package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.event.CardEffect.*;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class PenaltyChainTest {
    private final UUID table = UUID.randomUUID(), round = UUID.randomUUID();

    private ColorCardsTabletop view(UUID id, int seat, int amount) {
        return new ColorCardsTabletop(table, id, ColorCardsTabletop.Phase.PLAYING,
                new PublicPiles(80, 3, DRAW_TWO, -1, RED, false),
                List.of(new Hand(1, 0, Optional.empty(), 6), new Hand(2, 2, Optional.empty(), 6)),
                Optional.of(new PublicTurn(seat, false, true, amount, Optional.empty())));
    }

    @Test
    public void onlyFirstEligibleReturnGetsBothBeatsThenTheNextChainCanSpendAgain() {
        var batch = new PlaybackFrame.Batch(view(round, 1, 6), view(round, 2, 0), List.of(
                new PublicAction(List.of(new Reversed(1, 2, false, true), new PenaltySent(1, 2, REVERSE, 6),
                        new PenaltySent(2, 1, DRAW_TWO, 8), new Reversed(1, 2, true, true),
                        new PenaltySent(1, 2, REVERSE, 8))),
                new PublicAction(List.of(new PenaltySent(2, 1, WILD_DRAW_FOUR, 12), new Reversed(1, 2, false, true),
                        new PenaltySent(1, 2, REVERSE, 12), new PenaltyAccepted(2, 12))),
                new PublicAction(List.of(new PenaltySent(1, 2, WILD_DRAW_FOUR, 4), new PenaltySent(2, 1, WILD_DRAW_FOUR, 8),
                        new PenaltySent(1, 2, WILD_DRAW_FOUR, 12), new PenaltyAccepted(2, 12)))));
        boolean[][] expected = {{false, false, false, true, true}, {false, false, false, false},
                {false, false, false, true}};
        for (int i = 0; i < expected.length; i++) {
            for (int j = 0; j < expected[i].length; j++) {
                var frame = new PlaybackFrame(batch, i, j, 1, 10, 400);
                assertEquals(expected[i][j], frame.penaltyHighlight());
                assertEquals(expected[i][j], frame.penaltyHighlight());
            }
        }
    }

    @Test
    public void legacyShieldOnlyResetsTheOrdinaryChainWhenItActuallyCancelsIt() {
        for (var use : ShieldUse.values()) {
            var state = new PenaltyChain(12, RED, true);
            var next = state.after(List.of(new PublicAction(List.of(new Shielded(2, use)))));
            assertEquals(use == ShieldUse.ORDINARY ? PenaltyChain.EMPTY : state, next);
        }
    }

    @Test
    public void skippingEveryFrameStillConsumesTheReturnButTheNextRoundStartsFresh() {
        var p = new TabletopPlayback();
        var current = view(round, 2, 12);
        p.receive(view(round, 1, 12), List.of(), 0);
        p.receive(current, List.of(new PublicAction(List.of(new Reversed(1, 2, false, true),
                new PenaltySent(1, 2, REVERSE, 12)))), 0);
        p.interrupt();
        p.receive(current, List.of(), 1000);
        var accept = List.of(new PublicAction(List.of(new PenaltyAccepted(2, 12))));
        p.receive(view(round, 1, 0), accept, 2000);
        assertFalse(p.scene(2200).penaltyEffect().orElseThrow().showpiece());
        var fresh = UUID.randomUUID();
        p.receive(view(fresh, 2, 12), List.of(), 3000);
        p.receive(view(fresh, 1, 0), accept, 4000);
        assertTrue(p.scene(4200).penaltyEffect().orElseThrow().showpiece());
    }
}
