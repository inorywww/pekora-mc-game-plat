package dev.gameplat.common.client.colorcards.tabletop.render;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.event.CardEffect.*;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class AttackPreviewTest {
    private final UUID table = UUID.randomUUID(), round = UUID.randomUUID();

    private ColorCardsTabletop view(PublicPiles piles, int seat, int amount, int count) {
        return new ColorCardsTabletop(table, round, ColorCardsTabletop.Phase.PLAYING, piles,
                List.of(new Hand(10, 3, Optional.empty(), count), new Hand(20, 1, Optional.empty(), 4)),
                Optional.of(new PublicTurn(seat, false, true, amount, Optional.empty())));
    }

    @Test
    public void pendingWildKeepsOldEdgeAndOnlyFlipsAtImpactWithoutDrawingFromStock() {
        var p = new TabletopPlayback();
        var old = view(new PublicPiles(60, 2, DRAW_TWO, -1, RED, false), 10, 2, 5);
        var pending = view(new PublicPiles(60, 3, WILD_DRAW_FOUR, -1, NONE, true), 10, 2, 4);
        var sent = view(new PublicPiles(60, 3, WILD_DRAW_FOUR, -1, GREEN, false), 20, 6, 4);
        p.receive(old, List.of(), 0);
        p.receive(pending, List.of(new PublicAction(List.of(new Played(10, NONE, WILD_DRAW_FOUR, -1)))), 0);
        for (int ms : new int[]{100, 300, 2000}) {
            var scene = p.scene(ms);
            assertTrue(scene.penaltyEffect().isEmpty());
            assertEquals(RED, scene.indicators().penaltyColor());
            assertEquals(2, scene.indicators().penalty());
        }
        p.receive(sent, List.of(new PublicAction(List.of(new ColorChosen(10, GREEN),
                new PenaltySent(10, 20, WILD_DRAW_FOUR, 6)))), 3000);
        assertEquals(RED, p.scene(3399).indicators().penaltyColor());
        for (int ms : new int[]{3400, 3519, 3520, 3799}) {
            var scene = p.scene(ms);
            var effect = scene.penaltyEffect().orElseThrow();
            assertEquals(PenaltyMotion.STACK, effect.motion());
            assertEquals(ms < 3520 ? RED : GREEN, effect.shownColor());
            assertEquals(ms < 3520 ? 2 : 6, effect.shownAmount());
            assertEquals(60, scene.piles().stockSize());
            assertEquals(4, scene.hands().get(1).count());
            assertTrue(scene.flights().isEmpty());
            assertTrue(scene.drawNotice().isEmpty());
        }
        assertEquals(20, p.scene(3800).indicators().penaltySeat());
        assertEquals(GREEN, p.scene(3800).indicators().penaltyColor());
    }
}
