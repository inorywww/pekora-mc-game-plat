package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight;
import dev.gameplat.common.client.colorcards.tabletop.animation.VictoryTiming;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.event.PublicAction.RoundEnded;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class VictoryPlaybackTest {
    private static final UUID TABLE = new UUID(70, 1), ROUND = new UUID(70, 2);
    private static final RoundEnded END = new RoundEnded(OptionalInt.of(15));
    private static final Played RED_FIVE = new Played(15, RED, NUMBER, 5);

    private static ColorCardsTabletop before(int count, int penalty) {
        return new ColorCardsTabletop(TABLE, ROUND, Phase.PLAYING,
                new PublicPiles(80, 4, NUMBER, 4, RED, false),
                List.of(new Hand(15, 2, Optional.of(new UUID(70, 3)), count), new Hand(11, 0, Optional.empty(), 8)),
                Optional.of(new PublicTurn(15, false, true, penalty, Optional.empty())));
    }

    private static ColorCardsTabletop after(Played card, int n, int remaining) {
        // 普通电脑已经离席，赢家仍可沿逻辑席找到实椅，公开画面不依赖人物实体。
        return new ColorCardsTabletop(TABLE, ROUND, Phase.SETTLED,
                new PublicPiles(80, 4 + n, card.kind(), card.number(), card.color(), false),
                List.of(new Hand(15, 2, Optional.empty(), 0), new Hand(11, 0, Optional.empty(), remaining)), Optional.empty());
    }

    @Test
    public void onlyLastCardOfLastActionIsGoldEvenWhenTheWinnerIsGone() {
        var p = new TabletopPlayback();
        var first = new PublicAction(List.of(new Played(11, RED, NUMBER, 3)));
        var run = new PublicAction(List.of(new Played(15, RED, NUMBER, 3), new Played(15, RED, NUMBER, 4), RED_FIVE, END));
        p.receive(before(3, 0), List.of(), 0);
        p.receive(after(RED_FIVE, 4, 7), List.of(first, run), 100);
        assertFalse(p.scene(170).flights().get(0).winning());
        var flights = p.scene(595).flights();
        assertEquals(List.of(false, false, true), flights.stream().map(CardFlight::winning).toList());
        var landing = p.scene(860 + 840);
        assertEquals(2, landing.roundEndEffect().orElseThrow().winnerChair().orElseThrow());
        assertEquals(VictoryTiming.LAND, landing.roundEndEffect().orElseThrow().progress(), .0001);
        assertTrue(landing.announceNotice().isEmpty());
        assertTrue(p.scene(2360).roundEndEffect().isEmpty());
    }

    @Test
    public void winningDefenseReleasesTheOldBandAtContactWithoutStartingAnAttackOrDrawing() {
        for (var kind : List.of(REVERSE, SKIP, DRAW_TWO, WILD_DRAW_FOUR, SHIELD)) {
            var p = new TabletopPlayback();
            var card = new Played(15, kind == SHIELD || kind == WILD_DRAW_FOUR ? NONE : RED, kind, -1);
            p.receive(before(1, 2), List.of(), 0);
            p.receive(after(card, 1, 8), List.of(new PublicAction(List.of(card, END))), 100);
            assertEquals(2, p.scene(339).indicators().penalty());
            for (long now : new long[]{340, 399, 400, 450}) {
                var scene = p.scene(now);
                var release = scene.penaltyEffect().orElseThrow();
                assertEquals(TabletopScene.PenaltyPhase.RELEASE, release.phase());
                assertFalse(release.showpiece());
                assertEquals(0, release.actualDraw());
                assertEquals(0, scene.indicators().penalty());
                assertTrue(scene.reverseEffect().isEmpty() && scene.colorSpread().isEmpty() && scene.shieldEffect().isEmpty());
            }
            assertTrue(p.scene(521).penaltyEffect().isEmpty());
        }
    }

    @Test
    public void finalWildWheelAndLightningNeverRevealAFollowUpEffect() {
        for (var kind : List.of(WILD, WILD_DRAW_FOUR, LIGHTNING, WHEEL)) {
            var p = new TabletopPlayback();
            var card = new Played(15, NONE, kind, -1);
            p.receive(before(1, 0), List.of(), 0);
            p.receive(after(card, 1, 8), List.of(new PublicAction(List.of(card, END))), 100);
            assertTrue(p.scene(220).flights().get(0).winning());
            for (int now = 400; now < 1900; now += 50) {
                var scene = p.scene(now);
                assertTrue(scene.roundEndEffect().isPresent());
                assertTrue(scene.lightning().isEmpty() && scene.announceNotice().isEmpty() && scene.flights().isEmpty());
                assertTrue(scene.colorSpread().isEmpty() && p.wheelAt(now).isEmpty());
                assertFalse(scene.piles().awaitingColor());
            }
        }
    }

    @Test
    public void backlogCannotShortenTheCrownOrLetThePreviousRoundReplay() {
        var p = new TabletopPlayback();
        var actions = new ArrayList<PublicAction>();
        for (int i = 0; i < 7; i++) actions.add(new PublicAction(List.of(new Played(11, RED, NUMBER, i))));
        actions.add(new PublicAction(List.of(RED_FIVE, END)));
        p.receive(before(1, 0), List.of(), 0);
        p.receive(after(RED_FIVE, 8, 1), actions, 50);
        assertTrue(p.scene(1549).flights().get(0).winning());
        assertEquals(0, p.scene(1550).roundEndEffect().orElseThrow().progress(), 0);
        assertEquals(VictoryTiming.LAND, p.scene(2390).roundEndEffect().orElseThrow().progress(), .0001);
        assertTrue(p.sample(3050).isEmpty());
        p.receive(after(RED_FIVE, 8, 1), actions, 3100);
        assertTrue(p.sample(3100).isEmpty());
    }
}
