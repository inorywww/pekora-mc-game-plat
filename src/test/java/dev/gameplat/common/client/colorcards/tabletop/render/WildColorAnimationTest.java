package dev.gameplat.common.client.colorcards.tabletop.render;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyPhase;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ColorChosen;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltySent;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.event.PublicAction.RoundEnded;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class WildColorAnimationTest {
    private static final UUID TABLE_ID = new UUID(52, 24);
    private static final UUID ROUND_ID = new UUID(52, 240);

    @Test
    public void wildShowsAwaitingRingThenSpreadsColorOver400msWithoutLingeringHalo() {
        var playback = new TabletopPlayback();
        var s0 = playing(20, 0, 1, RED, NUMBER, 5, false);
        var sAwait = playing(20, 0, 2, NONE, WILD, -1, true);
        var sChosen = playing(30, 0, 2, BLUE, WILD, -1, false);

        // 1) 打出万能牌：0..300ms 飞牌中不亮四色环；落地后进入待选状态亮起四色环。
        playback.receive(s0, List.of(), 0);
        playback.receive(sAwait, List.of(new PublicAction(List.of(new Played(20, NONE, WILD, -1)))), 0);
        var flying = playback.scene(150);
        assertFalse(TabletopRenderer.showsWildColorRing(playback.latest(), flying));
        assertTrue(flying.colorSpread().isEmpty());

        var awaiting = playback.scene(300);
        assertTrue(awaiting.piles().awaitingColor());
        assertTrue(TabletopRenderer.showsWildColorRing(playback.latest(), awaiting));
        assertTrue(awaiting.colorSpread().isEmpty());

        // 2) 确认选色为蓝：精确 400ms 牌内扩色，期间待选环立即收起，结束后切为蓝顶牌且无残留光环。
        playback.receive(sChosen, List.of(new PublicAction(List.of(new ColorChosen(20, BLUE)))), 500);
        assertEquals(400, playback.sample(500).orElseThrow().durationMillis());

        var spreading = playback.scene(700);
        var spread = spreading.colorSpread().orElseThrow();
        assertEquals(BLUE, spread.color());
        assertEquals(0.5f, spread.progress(), 1e-4f);
        assertEquals(NONE, spreading.piles().faceColor());
        assertFalse("扩色期间不得继续显示待选四色环",
                TabletopRenderer.showsWildColorRing(playback.latest(), spreading));

        var confirmed = playback.scene(900);
        assertTrue(confirmed.colorSpread().isEmpty());
        assertEquals(BLUE, confirmed.piles().faceColor());
        assertFalse(confirmed.piles().awaitingColor());
        assertFalse("选色完成后不得残留常驻光环",
                TabletopRenderer.showsWildColorRing(playback.latest(), confirmed));
    }

    @Test
    public void wildDrawFourSpreadsColorFor400msBeforeTransferringPenalty() {
        var playback = new TabletopPlayback();
        var sAwait = playing(20, 0, 2, NONE, WILD_DRAW_FOUR, -1, true);
        var sAfter = playing(30, 4, 2, GREEN, WILD_DRAW_FOUR, -1, false);

        playback.receive(sAwait, List.of(), 0);
        assertTrue(TabletopRenderer.showsWildColorRing(playback.latest(), playback.scene(0)));

        playback.receive(sAfter, List.of(new PublicAction(List.of(
                new ColorChosen(20, GREEN),
                new PenaltySent(20, 30, WILD_DRAW_FOUR, 4)))), 100);

        // 100..500ms：先完成 400ms 绿色牌内扩色，+4 惩罚尚未传递。
        var midSpread = playback.scene(300);
        assertEquals(GREEN, midSpread.colorSpread().orElseThrow().color());
        assertTrue(midSpread.penaltyEffect().isEmpty());
        assertFalse(TabletopRenderer.showsWildColorRing(playback.latest(), midSpread));

        // 500..900ms：扩色完成、顶牌已变绿，随后传递 +4 惩罚。
        var midPenalty = playback.scene(700);
        assertTrue(midPenalty.colorSpread().isEmpty());
        assertEquals(GREEN, midPenalty.piles().faceColor());
        assertFalse(midPenalty.piles().awaitingColor());
        var penalty = midPenalty.penaltyEffect().orElseThrow();
        assertEquals(PenaltyPhase.SEND, penalty.phase());
        assertEquals(4, penalty.amount());
        assertEquals(0, penalty.sourceChair());
        assertEquals(1, penalty.targetChair());
        assertFalse(TabletopRenderer.showsWildColorRing(playback.latest(), midPenalty));

        // 900ms 后全部短暂动画结束，无残留光环。
        var done = playback.scene(900);
        assertTrue(done.colorSpread().isEmpty());
        assertTrue(done.penaltyEffect().isEmpty());
        assertFalse(TabletopRenderer.showsWildColorRing(playback.latest(), done));
    }

    @Test
    public void winningWildAndWildDrawFourSkipColorSelectionAndLeaveNoHalo() {
        for (CardKind kind : List.of(WILD, WILD_DRAW_FOUR)) {
            var playback = new TabletopPlayback();
            var before = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                    new PublicPiles(80, 1, NUMBER, 5, RED, false),
                    List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 1),
                            new Hand(30, 1, Optional.of(new UUID(1, 2)), 4)),
                    Optional.of(new PublicTurn(20, false, true, 0, Optional.empty())));
            var settled = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.SETTLED,
                    new PublicPiles(80, 2, kind, -1, NONE, false),
                    List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 0),
                            new Hand(30, 1, Optional.of(new UUID(1, 2)), 4)),
                    Optional.empty());

            playback.receive(before, List.of(), 0);
            playback.receive(settled, List.of(new PublicAction(List.of(
                    new Played(20, NONE, kind, -1),
                    new RoundEnded(OptionalInt.of(20))))), 0);

            for (int t : new int[]{0, 150, 300, 600, 1_300}) {
                var scene = playback.scene(t);
                assertTrue(scene.colorSpread().isEmpty());
                assertTrue(scene.penaltyEffect().isEmpty());
                assertFalse("收尾万能牌不得触发或残留待选四色环 (t=" + t + ")",
                        TabletopRenderer.showsWildColorRing(playback.latest(), scene));
            }
            assertEquals(kind, playback.scene(1_300).piles().kind());
            assertEquals(NONE, playback.scene(1_300).piles().faceColor());
            assertFalse(playback.scene(1_300).piles().awaitingColor());
        }
    }

    @Test
    public void pauseInterruptAndLateJoinRespectAwaitingColorWithoutLingeringHalo() {
        var sAwait = playing(20, 0, 2, NONE, WILD, -1, true);
        var sChosen = playing(30, 0, 2, YELLOW, WILD, -1, false);

        // 中途加入正在待选色：立即显示四色环且无扩色动画。
        var lateAwait = new TabletopPlayback();
        lateAwait.receive(sAwait, List.of(), 1_000);
        assertTrue(TabletopRenderer.showsWildColorRing(lateAwait.latest(), lateAwait.scene(1_000)));
        assertTrue(lateAwait.scene(1_000).colorSpread().isEmpty());

        // 中途加入已选定颜色：不显示四色环，直接展示已着色顶牌。
        var lateChosen = new TabletopPlayback();
        lateChosen.receive(sChosen, List.of(), 1_000);
        assertFalse(TabletopRenderer.showsWildColorRing(lateChosen.latest(), lateChosen.scene(1_000)));
        assertEquals(YELLOW, lateChosen.scene(1_000).piles().faceColor());

        // 扩色中途暂停：立即结束扩色并直接显示已确认色，无残留光环。
        var playback = new TabletopPlayback();
        playback.receive(sAwait, List.of(), 0);
        playback.receive(sChosen, List.of(new PublicAction(List.of(new ColorChosen(20, YELLOW)))), 0);
        assertTrue(playback.scene(200).colorSpread().isPresent());
        var paused = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PAUSED,
                sChosen.piles(), sChosen.hands(), sChosen.turn());
        playback.receive(paused, List.of(), 250);
        var pausedScene = playback.scene(250);
        assertTrue(pausedScene.colorSpread().isEmpty());
        assertEquals(YELLOW, pausedScene.piles().faceColor());
        assertFalse(TabletopRenderer.showsWildColorRing(playback.latest(), pausedScene));
    }

    private static ColorCardsTabletop playing(int actingSeat, int penalty, int discard,
                                              CardColor faceColor, CardKind kind, int number,
                                              boolean awaitingColor) {
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(90, discard, kind, number, faceColor, awaitingColor),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 5),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), 5)),
                Optional.of(new PublicTurn(actingSeat, false, true, penalty, Optional.empty())));
    }
}
