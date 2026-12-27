package dev.gameplat.common.client.colorcards.tabletop.render;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningPhase;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ColorChosen;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltySent;
import dev.gameplat.engine.games.colorcards.event.CardEffect.Reversed;
import dev.gameplat.engine.games.colorcards.event.CardEffect.Skipped;
import dev.gameplat.engine.games.colorcards.event.LightningEffect.Checked;
import dev.gameplat.engine.games.colorcards.event.LightningEffect.Passed;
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

public class LightningHoldPassTest {
    private static final UUID TABLE_ID = new UUID(52, 26);
    private static final UUID ROUND_ID = new UUID(52, 260);

    @Test
    public void powerLadderGrowsUpwardsAndOutwardsAndBranchesFromFive() {
        double width = 0, height = 0;
        for (int power = 2; power <= 8; power++) {
            var style = LightningStyle.of(power);
            assertTrue(style.width() > width);
            assertTrue(style.height() > height);
            assertTrue(style.width() <= 3.6 && style.height() <= 1.6);
            assertEquals(power >= 5, style.branches() > 0);
            assertEquals(power == 8, style.capped());
            width = style.width();
            height = style.height();
        }
        assertEquals(1.9, LightningStyle.of(2).width(), .0001);
        assertEquals(.8, LightningStyle.of(2).height(), .0001);
        assertEquals(2.3, LightningStyle.of(4).width(), .0001);
        assertEquals(1.05, LightningStyle.of(4).height(), .0001);
        assertEquals(2.9, LightningStyle.of(6).width(), .0001);
        assertEquals(1.3, LightningStyle.of(6).height(), .0001);
        assertEquals(3.6, LightningStyle.of(8).width(), .0001);
        assertEquals(1.6, LightningStyle.of(8).height(), .0001);
    }

    @Test
    public void castAndMissUpgradesPowerBeforeWaitingForSeatActionToPassBackToCaster() {
        var playback = new TabletopPlayback();
        var s0 = twoSeats(20, true, 0, 1, RED, NUMBER, 9, false, Optional.empty());
        var sHeldB = twoSeats(30, true, 0, 1, RED, NUMBER, 9, false,
                Optional.of(new PublicTurn.Bolt(3, RED, false)));

        // 1) A 施放闪电：0..300ms 飞出且不盖弃牌堆顶，300..700ms 威力 2 顺时针传向 B，700..1200ms 未中先增强至 3。
        playback.receive(s0, List.of(), 0);
        playback.receive(sHeldB, List.of(new PublicAction(List.of(
                new Played(20, NONE, LIGHTNING, -1),
                new Passed(20, 30, true, 2),
                new Checked(30, RED, BLUE, 3)))), 0);

        var flying = playback.scene(150);
        assertEquals(1, flying.flights().size());
        assertEquals(NUMBER, flying.piles().kind());
        assertTrue("闪电牌尚未落场前不提前出现雷云", flying.lightning().isEmpty());

        var passing = playback.scene(500);
        assertEquals("非收尾闪电不进弃牌堆顶", NUMBER, passing.piles().kind());
        assertEquals(1, passing.piles().discardSize());
        var passState = passing.lightning().orElseThrow();
        assertEquals(LightningPhase.PASSING, passState.phase());
        assertEquals(0, passState.chair());
        assertEquals(1, passState.targetChair());
        assertTrue(passState.clockwise());
        assertTrue(passState.summoned());
        assertEquals(2, passState.power());
        assertEquals(0.5f, passState.progress(), 1e-4f);

        // 判定前半段仍显示判定前威力 2，后半段未中立刻增强为 3，悬于 B 席。
        var checkingEarly = playback.scene(800);
        assertEquals(LightningPhase.HELD, checkingEarly.lightning().orElseThrow().phase());
        assertEquals(1, checkingEarly.lightning().orElseThrow().chair());
        assertEquals(2, checkingEarly.lightning().orElseThrow().power());
        assertEquals(2, checkingEarly.lightningCheck().orElseThrow().powerAfter());
        assertFalse(checkingEarly.lightningCheck().orElseThrow().hit());

        var checkingLate = playback.scene(1_050);
        assertEquals(LightningPhase.HELD, checkingLate.lightning().orElseThrow().phase());
        assertEquals(1, checkingLate.lightning().orElseThrow().chair());
        assertEquals(3, checkingLate.lightning().orElseThrow().power());
        assertEquals(3, checkingLate.lightningCheck().orElseThrow().powerAfter());
        assertTrue(checkingLate.lightningStrike().isEmpty());

        // 2) B 打出万能牌进入待选色窗口：操作未结束，雷云必须继续留在 B 席，威力保持 3 不提前传递。
        var sAwaitColor = twoSeats(30, false, 0, 2, NONE, WILD, -1, true,
                Optional.of(new PublicTurn.Bolt(3, RED, false)));
        playback.receive(sAwaitColor, List.of(new PublicAction(List.of(new Played(30, NONE, WILD, -1)))), 1_300);

        var duringWildPlay = playback.scene(1_450);
        assertEquals("B 出牌飞行期间雷云持续悬于 B 席不闪烁",
                1, duringWildPlay.lightning().orElseThrow().chair());
        assertEquals(3, duringWildPlay.lightning().orElseThrow().power());

        var waitingColor = playback.scene(1_650);
        assertEquals(LightningPhase.HELD, waitingColor.lightning().orElseThrow().phase());
        assertEquals(1, waitingColor.lightning().orElseThrow().chair());
        assertEquals(3, waitingColor.lightning().orElseThrow().power());

        // 3) B 确认绿色后先完成 800ms 扩色，雷云仍停在 B，随后按新方向传回 A。
        var sBackToA = twoSeats(20, false, 0, 2, GREEN, WILD, -1, false,
                Optional.of(new PublicTurn.Bolt(4, GREEN, false)));
        playback.receive(sBackToA, List.of(new PublicAction(List.of(
                new ColorChosen(30, GREEN),
                new Passed(30, 20, false, 3),
                new Checked(20, GREEN, YELLOW, 4)))), 1_700);

        var duringSpread = playback.scene(2_100);
        assertEquals(.5f, duringSpread.colorSpread().orElseThrow().progress(), 1e-4f);
        assertEquals(LightningPhase.HELD, duringSpread.lightning().orElseThrow().phase());
        assertEquals(1, duringSpread.lightning().orElseThrow().chair());
        assertEquals(3, duringSpread.lightning().orElseThrow().power());

        assertEquals(LightningPhase.HELD, playback.scene(2_499).lightning().orElseThrow().phase());
        assertTrue(playback.scene(2_500).colorSpread().isEmpty());
        assertEquals(LightningPhase.PASSING, playback.scene(2_500).lightning().orElseThrow().phase());
        var passingBack = playback.scene(2_700);
        var backState = passingBack.lightning().orElseThrow();
        assertEquals(LightningPhase.PASSING, backState.phase());
        assertEquals(.5f, backState.progress(), 1e-4f);
        assertFalse(backState.summoned());
        assertEquals(GREEN, passingBack.piles().faceColor());
        assertEquals(NONE, waitingColor.piles().faceColor());
        assertTrue(waitingColor.piles().awaitingColor());
        assertEquals(1, backState.chair());
        assertEquals(0, backState.targetChair());
        assertFalse("按最新逆时针方向传回施放者", backState.clockwise());
        assertEquals(3, backState.power());

        var heldByCaster = playback.scene(3_400);
        assertEquals(LightningPhase.HELD, heldByCaster.lightning().orElseThrow().phase());
        assertEquals(0, heldByCaster.lightning().orElseThrow().chair());
        assertEquals(4, heldByCaster.lightning().orElseThrow().power());
    }

    @Test
    public void reversalAndSkipPassAlongLatestDirectionAndReachCaster() {
        // 1) 三人局防御反转：C(椅2) 持威力 4 雷云打反转，操作完毕后沿新逆时针方向传回 B(椅1)。
        var playback = new TabletopPlayback();
        var sC = threeSeats(40, true, 2, 2, RED, DRAW_TWO, -1,
                Optional.of(new PublicTurn.Bolt(4, RED, false)));
        var sB = threeSeats(30, false, 2, 3, RED, REVERSE, -1,
                Optional.of(new PublicTurn.Bolt(4, RED, true)));

        playback.receive(sC, List.of(), 0);
        playback.receive(sB, List.of(new PublicAction(List.of(
                new Played(40, RED, REVERSE, -1),
                new Reversed(40, 30, false, true),
                new PenaltySent(40, 30, REVERSE, 2),
                new Passed(40, 30, false, 4),
                new Checked(30, RED, RED, 4)))), 0);

        // 0..300(Played) / 300..900(Reversed) / 900..1500(PenaltySent) 期间雷云留在 C 席。
        assertEquals(2, playback.scene(150).lightning().orElseThrow().chair());
        assertEquals(2, playback.scene(550).lightning().orElseThrow().chair());
        assertEquals(2, playback.scene(1_000).lightning().orElseThrow().chair());

        // 1500..1900ms：沿反转后的逆时针方向由 C 传向 B。
        var passBack = playback.scene(1_700).lightning().orElseThrow();
        assertEquals(LightningPhase.PASSING, passBack.phase());
        assertEquals(2, passBack.chair());
        assertEquals(1, passBack.targetChair());
        assertFalse(passBack.clockwise());
        assertEquals(4, passBack.power());

        // 2) 跳过连传回到施放者 A(椅0)：B(椅1) 持威力 3 打跳过 -> C(椅2) 未中升 4 -> 跳过 C -> 再传回 A(椅0)。
        var skipPlayback = new TabletopPlayback();
        var sBeforeSkip = threeSeats(30, true, 0, 2, RED, NUMBER, 5,
                Optional.of(new PublicTurn.Bolt(3, RED, false)));
        var sAfterSkip = threeSeats(20, true, 0, 3, RED, SKIP, -1,
                Optional.of(new PublicTurn.Bolt(4, RED, true)));

        var actions = List.of(new PublicAction(List.of(
                new Played(30, RED, SKIP, -1),
                new Passed(30, 40, true, 3),
                new Checked(40, RED, GREEN, 4),
                new Skipped(30, 40),
                new Passed(40, 20, true, 4),
                new Checked(20, RED, RED, 4))));
        skipPlayback.receive(sBeforeSkip, List.of(), 0);
        skipPlayback.receive(sAfterSkip, actions, 0);

        // 300..700: B -> C (威力 3)
        var leg1 = skipPlayback.scene(500).lightning().orElseThrow();
        assertEquals(LightningPhase.PASSING, leg1.phase());
        assertEquals(1, leg1.chair());
        assertEquals(2, leg1.targetChair());
        assertEquals(3, leg1.power());

        // 1200..2000ms，先完成判定，再落章，增强后的雷云留在 C 席。
        assertTrue(skipPlayback.scene(1_199).lightningCheck().isPresent());
        assertTrue(skipPlayback.scene(1_199).skipEffect().isEmpty());
        assertTrue(skipPlayback.scene(1_200).lightningCheck().isEmpty());
        assertEquals(-1, skipPlayback.scene(1_519).stampedSeat());
        assertEquals(40, skipPlayback.scene(1_520).stampedSeat());
        var duringSkip = skipPlayback.scene(1_600);
        assertEquals(.5f, duringSkip.skipEffect().orElseThrow().progress(), 1e-4f);
        assertEquals(LightningPhase.HELD, duringSkip.lightning().orElseThrow().phase());
        assertEquals(2, duringSkip.lightning().orElseThrow().chair());
        assertEquals(4, duringSkip.lightning().orElseThrow().power());

        // 2000..2400ms，C 向施放者 A 传回威力 4 的雷云。
        assertEquals(40, skipPlayback.scene(1_999).stampedSeat());
        assertEquals(-1, skipPlayback.scene(2_000).stampedSeat());
        var leg2 = skipPlayback.scene(2_200).lightning().orElseThrow();
        assertEquals(LightningPhase.PASSING, leg2.phase());
        assertEquals(.5f, leg2.progress(), 1e-4f);
        assertEquals(2, leg2.chair());
        assertEquals(0, leg2.targetChair());
        assertEquals(4, leg2.power());

        // 服务端只有 2 秒展示窗口时，保留第一次判定，再压缩跳过和传云，不能侵占新决策。
        var bounded = new TabletopPlayback();
        var turn = new PublicTurn(20, false, true, 0, sAfterSkip.turn().orElseThrow().bolt(), 2_000);
        var transition = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                sAfterSkip.piles(), sAfterSkip.hands(), Optional.of(turn));
        bounded.receive(sBeforeSkip, List.of(), 0);
        bounded.receive(transition, actions, 0);
        assertTrue(bounded.scene(1_199).lightningCheck().isPresent());
        long skipEnd = bounded.sample(1_200).orElseThrow().endsAtMillis();
        assertTrue(skipEnd > 1_200 && skipEnd < 2_000);
        long stamp = 1_200 + (long) Math.ceil((skipEnd - 1_200) * .4);
        assertEquals(-1, bounded.scene(stamp - 1).stampedSeat());
        assertEquals(40, bounded.scene(stamp).stampedSeat());
        assertEquals(LightningPhase.PASSING, bounded.scene(skipEnd).lightning().orElseThrow().phase());
        assertTrue(bounded.scene(1_999).lightningCheck().isPresent());
        assertTrue(bounded.sample(2_000).isEmpty());
    }

    @Test
    public void pauseInterruptLateJoinAndSettlementCleanUpLightning() {
        var capBolt = Optional.of(new PublicTurn.Bolt(8, YELLOW, false));
        var before = twoSeats(20, true, 0, 2, RED, NUMBER, 3, false,
                Optional.of(new PublicTurn.Bolt(7, YELLOW, false)));
        var after = twoSeats(30, true, 0, 3, RED, NUMBER, 4, false, capBolt);

        // 迟加入直接展示封顶威力 8 的持有态，不播旧传递。
        var lateJoin = new TabletopPlayback();
        lateJoin.receive(after, List.of(), 5_000);
        var lateState = lateJoin.scene(5_000).lightning().orElseThrow();
        assertEquals(LightningPhase.HELD, lateState.phase());
        assertEquals(1, lateState.chair());
        assertEquals(8, lateState.power());
        assertTrue(lateState.style().capped());

        // 传递中途暂停：立即切回权威持有态（无传递中残留）。
        var playback = new TabletopPlayback();
        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(
                new Played(20, RED, NUMBER, 4),
                new Passed(20, 30, true, 7),
                new Checked(30, YELLOW, BLUE, 8)))), 0);
        assertEquals(LightningPhase.PASSING, playback.scene(500).lightning().orElseThrow().phase());

        var paused = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PAUSED,
                after.piles(), after.hands(), after.turn());
        playback.receive(paused, List.of(), 550);
        var pausedState = playback.scene(550).lightning().orElseThrow();
        assertEquals(LightningPhase.HELD, pausedState.phase());
        assertEquals(1, pausedState.chair());
        assertEquals(8, pausedState.power());

        // 终局后不再残留雷云。
        var settled = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.SETTLED,
                new PublicPiles(80, 4, NUMBER, 5, RED, false),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 0),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), 4)),
                Optional.empty());
        var winPlayback = new TabletopPlayback();
        winPlayback.receive(after, List.of(), 0);
        winPlayback.receive(settled, List.of(new PublicAction(List.of(
                new Played(20, RED, NUMBER, 5),
                new RoundEnded(OptionalInt.of(20))))), 0);
        assertTrue(winPlayback.scene(400).lightning().isEmpty());
        assertTrue(winPlayback.scene(1_500).lightning().isEmpty());
    }

    private static ColorCardsTabletop twoSeats(int actingSeat, boolean clockwise, int penalty, int discard,
                                               CardColor faceColor, CardKind kind, int number,
                                               boolean awaitingColor, Optional<PublicTurn.Bolt> bolt) {
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(90, discard, kind, number, faceColor, awaitingColor),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 5),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), 5)),
                Optional.of(new PublicTurn(actingSeat, false, clockwise, penalty, bolt)));
    }

    private static ColorCardsTabletop threeSeats(int actingSeat, boolean clockwise, int penalty, int discard,
                                                 CardColor faceColor, CardKind kind, int number,
                                                 Optional<PublicTurn.Bolt> bolt) {
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(90, discard, kind, number, faceColor, false),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 5),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), 5),
                        new Hand(40, 2, Optional.of(new UUID(1, 3)), 5)),
                Optional.of(new PublicTurn(actingSeat, false, clockwise, penalty, bolt)));
    }
}
