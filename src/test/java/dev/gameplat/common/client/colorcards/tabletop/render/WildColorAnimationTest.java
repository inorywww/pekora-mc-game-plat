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
    public void wildShowsAwaitingRingThenSpreadsColorOver800msWithoutLingeringHalo() {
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

        // 收到公开选色才从牌心扩到桌沿。扩色期间牌面底图仍处于无色状态。
        assertTrue(TabletopRenderer.showsWildColorRing(playback.latest(), playback.scene(499)));
        playback.receive(sChosen, List.of(new PublicAction(List.of(new ColorChosen(20, BLUE)))), 500);
        assertEquals(800, playback.sample(500).orElseThrow().durationMillis());
        var start = playback.scene(500);
        assertEquals(0f, start.colorSpread().orElseThrow().progress(), 0f);
        assertFalse(TabletopRenderer.showsWildColorRing(playback.latest(), start));

        var spreading = playback.scene(900);
        var spread = spreading.colorSpread().orElseThrow();
        assertEquals(BLUE, spread.color());
        assertEquals(0.5f, spread.progress(), 1e-4f);
        assertEquals(NONE, spreading.piles().faceColor());
        assertFalse("扩色期间不得继续显示待选四色环",
                TabletopRenderer.showsWildColorRing(playback.latest(), spreading));

        assertEquals(799f / 800, playback.scene(1_299).colorSpread().orElseThrow().progress(), 1e-5f);
        var confirmed = playback.scene(1_300);
        assertTrue(confirmed.colorSpread().isEmpty());
        assertEquals(BLUE, confirmed.piles().faceColor());
        assertFalse(confirmed.piles().awaitingColor());
        assertFalse("选色完成后不得残留常驻光环",
                TabletopRenderer.showsWildColorRing(playback.latest(), confirmed));
    }

    @Test
    public void wildDrawFourSpreadsColorFor800msBeforeTransferringPenalty() {
        var playback = new TabletopPlayback();
        var sAwait = playing(20, 0, 2, NONE, WILD_DRAW_FOUR, -1, true);
        var sAfter = playing(30, 4, 2, GREEN, WILD_DRAW_FOUR, -1, false);

        playback.receive(sAwait, List.of(), 0);
        assertTrue(TabletopRenderer.showsWildColorRing(playback.latest(), playback.scene(0)));

        playback.receive(sAfter, List.of(new PublicAction(List.of(
                new ColorChosen(20, GREEN),
                new PenaltySent(20, 30, WILD_DRAW_FOUR, 4)))), 100);

        // 扩色的末帧仍不传递 +4。
        for (int ms : new int[]{100, 500, 899}) {
            var spreading = playback.scene(ms);
            assertEquals(GREEN, spreading.colorSpread().orElseThrow().color());
            assertTrue(spreading.penaltyEffect().isEmpty());
            assertFalse(TabletopRenderer.showsWildColorRing(playback.latest(), spreading));
        }

        // 第 900 毫秒换绿顶牌，同时开始 600 毫秒传递。
        var transfer = playback.scene(900);
        assertTrue(transfer.colorSpread().isEmpty());
        assertEquals(GREEN, transfer.piles().faceColor());
        assertEquals(0f, transfer.penaltyEffect().orElseThrow().progress(), 0f);
        var midPenalty = playback.scene(1_200);
        assertTrue(midPenalty.colorSpread().isEmpty());
        assertEquals(GREEN, midPenalty.piles().faceColor());
        assertFalse(midPenalty.piles().awaitingColor());
        var penalty = midPenalty.penaltyEffect().orElseThrow();
        assertEquals(PenaltyPhase.SEND, penalty.phase());
        assertEquals(4, penalty.amount());
        assertEquals(0, penalty.sourceChair());
        assertEquals(1, penalty.targetChair());
        assertFalse(TabletopRenderer.showsWildColorRing(playback.latest(), midPenalty));

        assertEquals(.5f, penalty.progress(), 1e-5f);
        var done = playback.scene(1_500);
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
        assertTrue(playback.scene(600).colorSpread().isPresent());
        var paused = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PAUSED,
                sChosen.piles(), sChosen.hands(), sChosen.turn());
        playback.receive(paused, List.of(), 650);
        var pausedScene = playback.scene(650);
        assertTrue(pausedScene.colorSpread().isEmpty());
        assertEquals(YELLOW, pausedScene.piles().faceColor());
        assertFalse(TabletopRenderer.showsWildColorRing(playback.latest(), pausedScene));
        playback.receive(sChosen, List.of(), 700);
        assertTrue(playback.scene(700).colorSpread().isEmpty());
        assertEquals(YELLOW, playback.scene(700).piles().faceColor());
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
