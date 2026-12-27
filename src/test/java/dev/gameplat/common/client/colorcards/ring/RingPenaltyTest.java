package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.scene.SceneSampler;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.event.CardEffect.*;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class RingPenaltyTest {
    private static final int A = 11, B = 13, C = 15, D = 17;
    private final UUID table = UUID.randomUUID(), round = UUID.randomUUID();
    private final List<Hand> hands = List.of(new Hand(A, 2, Optional.empty(), 7), new Hand(B, 3, Optional.empty(), 7),
            new Hand(C, 0, Optional.empty(), 7), new Hand(D, 1, Optional.empty(), 7));
    private final ColorCardsTabletop before = new ColorCardsTabletop(table, round, ColorCardsTabletop.Phase.PLAYING,
            new PublicPiles(85, 1, NUMBER, 3, RED, false), hands, Optional.of(new PublicTurn(A, false, true, 0, Optional.empty())));
    private final ColorCardsTabletop after = new ColorCardsTabletop(table, round, ColorCardsTabletop.Phase.PLAYING,
            new PublicPiles(77, 6, DRAW_TWO, -1, BLUE, false), hands, Optional.of(new PublicTurn(C, false, false, 0, Optional.empty())));
    private final PlaybackFrame.Batch batch = new PlaybackFrame.Batch(before, after, List.of(
            action(new Played(A, RED, DRAW_TWO, -1), new PenaltySent(A, B, DRAW_TWO, 2)),
            action(new Played(B, NONE, WILD_DRAW_FOUR, -1), new ColorChosen(B, GREEN), new PenaltySent(B, C, WILD_DRAW_FOUR, 6)),
            action(new Played(C, GREEN, REVERSE, -1), new Reversed(C, B, false, true), new PenaltySent(C, B, REVERSE, 6)),
            action(new Played(B, GREEN, SKIP, -1), new PenaltySent(B, A, SKIP, 6)),
            action(new Played(A, BLUE, DRAW_TWO, -1), new PenaltySent(A, D, DRAW_TWO, 8)),
            action(new PenaltyAccepted(D, 8), new Drew(D, 8))));

    private static PublicAction action(Event... events) {
        return new PublicAction(List.of(events));
    }

    private TabletopScene at(int action, int event, int percent) {
        var frame = new PlaybackFrame(batch, action, event, 1, percent, 100);
        return SceneSampler.sample(after, Optional.of(frame));
    }

    private void mark(TabletopScene scene, int seat, int amount, CardColor color) {
        assertEquals(new RingPenalty(seat, amount, color, 1), RingPenalty.projected(scene));
        assertEquals(85, scene.piles().stockSize());
        assertTrue(scene.drawNotice().isEmpty());
    }

    @Test
    public void fourPlayersFollowThePublicChainEvenWhenTheLatestSnapshotHasAlreadyDealt() {
        assertEquals(-1, RingPenalty.projected(at(0, 0, 90)).seat());
        mark(at(0, 1, 60), B, 2, RED);
        assertEquals(LAUNCH, at(0, 1, 40).penaltyEffect().orElseThrow().motion());
        mark(at(1, 1, 95), B, 2, RED);
        mark(at(1, 2, 29), B, 2, RED);
        mark(at(1, 2, 30), C, 6, GREEN);
        mark(at(2, 1, 75), C, 6, GREEN);
        assertEquals(PRESS, at(2, 1, 50).penaltyEffect().orElseThrow().motion());
        assertTrue(at(2, 1, 49).visualClockwise());
        assertFalse(at(2, 1, 50).visualClockwise());
        var reflection = at(2, 2, 30);
        assertEquals(REFLECT, reflection.penaltyEffect().orElseThrow().motion());
        assertFalse(reflection.penaltyEffect().orElseThrow().showpiece());
        assertTrue(reflection.bonusNotice().isEmpty());
        mark(reflection, B, 6, GREEN);
        mark(at(3, 1, 29), B, 6, GREEN);
        var pass = at(3, 1, 50);
        assertEquals(PASS, pass.penaltyEffect().orElseThrow().motion());
        assertEquals(-1, pass.stampedSeat());
        assertFalse(pass.visualClockwise());
        mark(pass, A, 6, GREEN);
        mark(at(4, 1, 29), A, 6, GREEN);
        mark(at(4, 1, 30), D, 8, BLUE);
        mark(at(5, 0, 17), D, 8, BLUE);
        var snapped = at(5, 0, 18);
        assertEquals(-1, RingPenalty.projected(snapped).seat());
        assertEquals(8, snapped.penaltyEffect().orElseThrow().actualDraw());
        assertEquals(85, snapped.piles().stockSize());
        assertEquals(-1, RingPenalty.projected(at(5, 1, 15)).seat());
        assertEquals(8, at(5, 1, 15).drawNotice().orElseThrow().count());
    }

    @Test
    public void badgeKeepsTimersVisibleAtAllGuiScales() {
        var mark = new RingPenalty(A, 12, BLUE, 1);
        for (int scale : new int[]{2, 3, 4}) {
            for (int seats = 2; seats <= 8; seats++) {
                var layout = RingLayout.arrange(List.of(A, B, C, D, 12, 13, 14, 15).subList(0, seats), true,
                        RingLayout.Order.CLOCKWISE, scale * 160, scale * 120);
                for (var slot : layout.slots()) {
                    if (seats >= 5) {
                        int x = RingPenalty.inset(layout, slot.x(), 24);
                        int y = RingPenalty.top(layout, slot, 13, false);
                        int active = RingPenalty.top(layout, slot, 13, true);
                        for (int target : new int[]{1, seats - 1}) {
                            int preview = (2 * layout.center() + layout.slots().get(target).y()) / 3;
                            assertTrue(active + 13 < preview - 5);
                        }
                        int pad = layout.faceSize() / 2 + 6;
                        for (var other : layout.slots()) {
                            assertTrue(x + 24 <= other.x() - pad || x >= other.x() + pad
                                    || y + 13 <= other.y() - pad || y >= other.y() + pad);
                        }
                        continue;
                    }
                    int x = mark.left(layout, slot, 24);
                    assertTrue(x >= 2);
                    int radius = layout.faceSize() / 2 + 6;
                    assertTrue(x + 24 < slot.x() - radius || x > slot.x() + radius);
                }
            }
        }
    }
}
