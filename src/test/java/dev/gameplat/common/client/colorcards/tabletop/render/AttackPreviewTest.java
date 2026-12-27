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
    public void batchedCrossColorStackStaysBlueUntilNextWildActuallyHits() {
        var p = new TabletopPlayback();
        p.receive(view(new PublicPiles(60, 2, DRAW_TWO, -1, RED, false), 10, 2, 5), List.of(), 0);
        // 一次推送同时包含跨色叠加、下一席打出摸四，最终顶牌已经无色。
        var pending = view(new PublicPiles(60, 4, WILD_DRAW_FOUR, -1, NONE, true), 20, 4, 4);
        p.receive(pending, List.of(new PublicAction(List.of(new Played(10, BLUE, DRAW_TWO, -1),
                        new PenaltySent(10, 20, DRAW_TWO, 4))),
                new PublicAction(List.of(new Played(20, NONE, WILD_DRAW_FOUR, -1)))), 0);
        assertEquals(BLUE, p.scene(1_100).indicators().penaltyColor());
        assertEquals(BLUE, p.scene(1_200).indicators().penaltyColor());
        assertTrue(p.scene(1_200).piles().awaitingColor());
        p.receive(view(new PublicPiles(60, 4, WILD_DRAW_FOUR, -1, GREEN, false), 10, 8, 4),
                List.of(new PublicAction(List.of(new ColorChosen(20, GREEN),
                        new PenaltySent(20, 10, WILD_DRAW_FOUR, 8)))), 2_000);
        assertEquals(BLUE, p.scene(2_799).indicators().penaltyColor());
        assertEquals(BLUE, p.scene(2_979).penaltyEffect().orElseThrow().shownColor());
        assertEquals(GREEN, p.scene(2_980).penaltyEffect().orElseThrow().shownColor());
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
        // 扩色只更新顶牌，叠加撞击前仍以原来红色的 +2 显示牌摞。
        var lastSpread = p.scene(3_799);
        assertEquals(GREEN, lastSpread.colorSpread().orElseThrow().color());
        assertTrue(lastSpread.penaltyEffect().isEmpty());
        assertEquals(RED, lastSpread.indicators().penaltyColor());
        for (int ms : new int[]{3_800, 3_979, 3_980, 4_399}) {
            var scene = p.scene(ms);
            assertTrue(scene.colorSpread().isEmpty());
            assertEquals(GREEN, scene.piles().faceColor());
            var effect = scene.penaltyEffect().orElseThrow();
            assertEquals(PenaltyMotion.STACK, effect.motion());
            assertEquals(ms < 3_980 ? RED : GREEN, effect.shownColor());
            assertEquals(ms < 3_980 ? 2 : 6, effect.shownAmount());
            assertEquals(60, scene.piles().stockSize());
            assertEquals(4, scene.hands().get(1).count());
            assertTrue(scene.flights().isEmpty());
            assertTrue(scene.drawNotice().isEmpty());
        }
        assertEquals(20, p.scene(4_400).indicators().penaltySeat());
        assertEquals(GREEN, p.scene(4_400).indicators().penaltyColor());
    }
}
