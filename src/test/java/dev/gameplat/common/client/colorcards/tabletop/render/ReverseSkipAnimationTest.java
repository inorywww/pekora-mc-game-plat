package dev.gameplat.common.client.colorcards.tabletop.render;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect.BonusGranted;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltySent;
import dev.gameplat.engine.games.colorcards.event.CardEffect.Reversed;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ShieldUse;
import dev.gameplat.engine.games.colorcards.event.CardEffect.Shielded;
import dev.gameplat.engine.games.colorcards.event.CardEffect.Skipped;
import dev.gameplat.engine.games.colorcards.event.CardEffect.TurnPassed;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class ReverseSkipAnimationTest {
    private static final UUID TABLE_ID = new UUID(52, 22);
    private static final UUID ROUND_ID = new UUID(52, 220);

    @Test
    public void earlyDeclineCancelsBothQueuedAndVisibleBonusLabels() {
        for (long at : List.of(400L, 1_099L, 1_250L)) {
            var playback = new TabletopPlayback();
            var after = twoPlayer(6, 7, false, 2, RED, REVERSE, -1);
            playback.receive(twoPlayer(7, 7, true, 1, RED, NUMBER, 5), List.of(), 0);
            playback.receive(after, List.of(new PublicAction(List.of(
                    new Played(20, RED, REVERSE, -1), new Reversed(20, 10, false, false),
                    new BonusGranted(20)))), 0);
            assertEquals(at > 1_100, playback.scene(at - 1).bonusNotice().isPresent());
            playback.receive(after, List.of(new PublicAction(List.of(new TurnPassed(20, true)))), at);
            assertEquals(at < 1_100, playback.scene(at).reverseEffect().isPresent());
            assertTrue(playback.scene(at).bonusNotice().isEmpty());
            assertTrue(playback.scene(at + 999).bonusNotice().isEmpty());
            assertEquals(1, playback.notices(at + 999).size());
            assertTrue(playback.notices(at + 1000).isEmpty());
        }
    }

    @Test
    public void sameBatchDeclineKeepsTheFlipButNeverShowsTheDeclinedBonus() {
        var playback = new TabletopPlayback();
        playback.receive(twoPlayer(7, 7, true, 1, RED, NUMBER, 5), List.of(), 0);
        playback.receive(twoPlayer(6, 7, false, 2, RED, REVERSE, -1), List.of(
                new PublicAction(List.of(new Played(20, RED, REVERSE, -1),
                        new Reversed(20, 10, false, false), new BonusGranted(20))),
                new PublicAction(List.of(new TurnPassed(20, true)))), 0);
        assertTrue(playback.scene(700).reverseEffect().isPresent());
        assertEquals(1, playback.notices(999).size());
        assertTrue(playback.notices(1000).isEmpty());
        assertTrue(playback.scene(1_100).bonusNotice().isEmpty());
        assertTrue(playback.scene(1250).bonusNotice().isEmpty());
    }

    @Test
    public void sameBatchDeclineDoesNotCancelANewBonusForTheSameSeat() {
        var playback = new TabletopPlayback();
        playback.receive(twoPlayer(7, 7, true, 1, RED, NUMBER, 5), List.of(), 0);
        playback.receive(twoPlayer(5, 6, true, 4, RED, REVERSE, -1), List.of(
                new PublicAction(List.of(new Played(20, RED, REVERSE, -1),
                        new Reversed(20, 10, false, false), new BonusGranted(20))),
                new PublicAction(List.of(new TurnPassed(20, true))),
                new PublicAction(List.of(new Played(10, RED, NUMBER, 3))),
                new PublicAction(List.of(new Played(20, RED, REVERSE, -1),
                        new Reversed(20, 10, true, false), new BonusGranted(20)))), 0);
        // 放弃不额外占用 400 ms。首轮翻面后连出两张，再翻一次才亮新奖励。
        assertTrue(playback.scene(1_100).bonusNotice().isEmpty());
        assertTrue(playback.scene(1_700).reverseEffect().orElseThrow().clockwise());
        assertFalse(playback.scene(2_099).visualClockwise());
        assertTrue(playback.scene(2_100).visualClockwise());
        assertTrue(playback.scene(2_499).bonusNotice().isEmpty());
        assertEquals(0, playback.scene(2_500).bonusNotice().orElseThrow().chair());
    }

    @Test
    public void activeReverseFlipsIn800msAndTwoPlayerBonusShowsInterruptibleNotice() {
        var playback = new TabletopPlayback();
        var before = twoPlayer(7, 7, true, 1, RED, NUMBER, 5);
        var after = twoPlayer(6, 7, false, 2, RED, REVERSE, -1);
        var action = new PublicAction(List.of(
                new Played(20, RED, REVERSE, -1),
                new Reversed(20, 10, false, false),
                new BonusGranted(20)));

        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(action), 0);

        // 0..300ms：反转牌飞行，尚未翻转方向环。
        assertTrue(playback.scene(150).reverseEffect().isEmpty());
        assertTrue(playback.scene(150).indicators().clockwise());
        assertTrue(playback.scene(150).bonusNotice().isEmpty());

        // 桌面与头像在翻转中点换向，追加出牌时箭头收回原席。
        assertTrue(playback.scene(299).reverseEffect().isEmpty());
        assertEquals(800, playback.sample(300).orElseThrow().durationMillis());
        assertTrue(playback.scene(699).visualClockwise());
        assertFalse(playback.scene(700).visualClockwise());
        var midRev = playback.scene(700).reverseEffect().orElseThrow();
        assertFalse(midRev.clockwise());
        assertFalse(midRev.defense());
        assertTrue(midRev.returning());
        assertEquals(0, midRev.arrivalChair());
        assertEquals(0, midRev.sourceChair());
        assertEquals(2, midRev.targetChair());
        assertEquals(0.5f, midRev.progress(), 1e-4f);

        // 1100ms：双人反转奖励「额外出牌 ×1」亮起，停留 1500ms（后 300ms 淡出）。
        assertTrue(playback.scene(1_099).reverseEffect().isPresent());
        assertTrue(playback.scene(1_099).bonusNotice().isEmpty());
        var atBonus = playback.scene(1_100);
        assertTrue(atBonus.reverseEffect().isEmpty());
        var bonus = atBonus.bonusNotice().orElseThrow();
        assertEquals(0, bonus.chair());
        assertEquals(1.0f, bonus.alpha(), 1e-4f);
        var label = (TranslatableContents) NoticeRenderer.bonusLabel().getContents();
        assertEquals("gui.pekora_game_plat.color_cards.reverse_bonus_notice", label.getKey());

        assertEquals(1.0f, playback.scene(2_300).bonusNotice().orElseThrow().alpha(), 1e-4f);
        assertEquals(0.5f, playback.scene(2_450).bonusNotice().orElseThrow().alpha(), 1e-4f);
        assertTrue(playback.scene(2_600).bonusNotice().isEmpty());

        // 玩家在奖励提示余辉期间立刻执行下一次动作时，提示立即被打断。
        var p2 = new TabletopPlayback();
        p2.receive(before, List.of(), 0);
        p2.receive(after, List.of(action), 0);
        assertTrue(p2.scene(1_200).bonusNotice().isPresent());
        p2.receive(twoPlayer(5, 7, false, 3, RED, NUMBER, 3),
                List.of(new PublicAction(List.of(new Played(20, RED, NUMBER, 3)))), 1_550);
        assertTrue("下一独立动作开始时应立即打断奖励提示", p2.scene(1_550).bonusNotice().isEmpty());
    }

    @Test
    public void sparseSkipFollowsTheChairRingAcrossTheFrontInBothDirections() {
        var hands = List.of(new Hand(20, 0, Optional.empty(), 7), new Hand(10, 4, Optional.empty(), 7),
                new Hand(30, 2, Optional.empty(), 7), new Hand(40, 7, Optional.empty(), 7));
        for (boolean clockwise : new boolean[]{true, false}) {
            int actor = clockwise ? 40 : 10;
            int next = clockwise ? 10 : 40;
            var before = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                    new PublicPiles(95, 1, NUMBER, 5, BLUE, false), hands,
                    Optional.of(new PublicTurn(actor, false, clockwise, 0, Optional.empty())));
            var after = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                    new PublicPiles(95, 2, SKIP, -1, BLUE, false), hands.stream().map(hand ->
                            hand.seat() == actor ? new Hand(actor, hand.chairIndex(), hand.operator(), 6) : hand).toList(),
                    Optional.of(new PublicTurn(next, false, clockwise, 0, Optional.empty())));
            var playback = new TabletopPlayback();
            playback.receive(before, List.of(), 0);
            playback.receive(after, List.of(new PublicAction(List.of(
                    new Played(actor, BLUE, SKIP, -1), new Skipped(actor, 20)))), 0);
            var skip = playback.scene(700).skipEffect().orElseThrow();
            assertEquals(clockwise ? 7 : 4, skip.sourceChair());
            assertEquals(0, skip.targetChair());
            assertEquals(clockwise ? 4 : 7, skip.nextChair());
            assertEquals(clockwise, skip.clockwise());
        }
    }

    @Test
    public void activeSkipStampsAtFortyPercentOf800msAndDefersBehindLightning() {
        // 情况 A：牌落地后播放 800ms，木章触桌才点亮禁止标记。
        var p1 = new TabletopPlayback();
        var before = twoPlayer(7, 7, true, 1, BLUE, NUMBER, 4);
        var after = twoPlayer(6, 7, true, 2, BLUE, SKIP, -1);
        p1.receive(before, List.of(), 0);
        p1.receive(after, List.of(new PublicAction(List.of(
                new Played(20, BLUE, SKIP, -1), new Skipped(20, 10)))), 0);
        assertTrue(p1.scene(299).skipEffect().isEmpty());
        assertEquals(800, p1.sample(300).orElseThrow().durationMillis());
        assertEquals(-1, p1.scene(619).stampedSeat());
        assertEquals(10, p1.scene(620).stampedSeat());
        var midSkip = p1.scene(700).skipEffect().orElseThrow();
        assertEquals(0, midSkip.sourceChair());
        assertEquals(2, midSkip.targetChair());
        assertFalse(midSkip.bypass());
        assertEquals(0, midSkip.nextChair());
        assertTrue(midSkip.clockwise());
        assertEquals(0, midSkip.amount());
        assertEquals(0.5f, midSkip.progress(), 1e-4f);
        assertEquals(10, p1.scene(1_099).stampedSeat());
        assertTrue(p1.scene(1_100).skipEffect().isEmpty());
        assertEquals(-1, p1.scene(1_100).stampedSeat());

        // 情况 B：目标席持有闪电时，等闪电防御完成后再播放跳过。
        var p2 = new TabletopPlayback();
        p2.receive(before, List.of(), 0);
        p2.receive(after, List.of(new PublicAction(List.of(new Played(20, BLUE, SKIP, -1)))), 0);
        assertTrue(p2.scene(350).skipEffect().isEmpty());

        var afterShield = twoPlayer(6, 6, true, 3, BLUE, SKIP, -1);
        p2.receive(afterShield, List.of(new PublicAction(List.of(
                new Played(10, NONE, SHIELD, -1),
                new Shielded(10, ShieldUse.LIGHTNING),
                new Skipped(20, 10)))), 500);
        // 500..800ms 护盾飞牌，800..1400ms 护盾挡雷：此时禁止符号仍未出现。
        assertTrue(p2.scene(650).skipEffect().isEmpty());
        assertTrue(p2.scene(1_100).skipEffect().isEmpty());
        // 1400..2200ms：防御结束，落章时刻也相应后移。
        assertTrue(p2.scene(1_399).skipEffect().isEmpty());
        assertEquals(800, p2.sample(1_400).orElseThrow().durationMillis());
        assertEquals(-1, p2.scene(1_719).stampedSeat());
        assertEquals(10, p2.scene(1_720).stampedSeat());
        var deferred = p2.scene(1_800).skipEffect().orElseThrow();
        assertEquals(0, deferred.sourceChair());
        assertEquals(2, deferred.targetChair());
        assertFalse(deferred.bypass());
        assertEquals(0.5f, deferred.progress(), 1e-4f);
        assertTrue(p2.scene(2_200).skipEffect().isEmpty());
    }

    @Test
    public void fastFollowUpAndSkippedFramesDoNotReplayTheFlipOrLeaveAStampAfterInterrupt() {
        var playback = new TabletopPlayback();
        playback.receive(twoPlayer(7, 7, true, 1, RED, NUMBER, 5), List.of(), 0);
        playback.receive(twoPlayer(6, 7, false, 2, RED, REVERSE, -1), List.of(
                new PublicAction(List.of(new Played(20, RED, REVERSE, -1),
                        new Reversed(20, 10, false, false), new BonusGranted(20)))), 0);
        // 还在翻转时已经提交追加单牌，最新快照立即生效，桌面按动作顺序追赶。
        var after = twoPlayer(5, 7, false, 3, RED, SKIP, -1);
        playback.receive(after, List.of(new PublicAction(List.of(
                new Played(20, RED, SKIP, -1), new Skipped(20, 10)))), 420);
        assertEquals(after, playback.latest());
        assertTrue(playback.scene(699).visualClockwise());
        assertFalse(playback.scene(700).visualClockwise());
        // 跨过奖励提示和第二张牌的飞行，直接采样落章之后的一帧。
        var landed = playback.scene(2_200);
        assertTrue(landed.reverseEffect().isEmpty());
        assertTrue(landed.bonusNotice().isEmpty());
        assertFalse(landed.skipEffect().orElseThrow().clockwise());
        assertEquals(10, landed.stampedSeat());
        playback.interrupt();
        assertEquals(-1, playback.scene(2_201).stampedSeat());
        assertFalse(playback.scene(2_201).visualClockwise());
        assertTrue(playback.sample(2_202).isEmpty());
    }

    @Test
    public void reverseAndSkipUseTheCurrentEventEvenWithAnEmptyChairAndALaterTurnInTheBatch() {
        var before = threePlayer(true, 1, RED, NUMBER, 9);
        var after = threePlayer(false, 3, RED, SKIP, -1);
        var playback = new TabletopPlayback();
        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(
                new PublicAction(List.of(new Played(20, RED, REVERSE, -1), new Reversed(20, 50, false, false))),
                new PublicAction(List.of(new Played(50, RED, SKIP, -1), new Skipped(50, 40)))), 0);
        var reverse = playback.scene(520).reverseEffect().orElseThrow();
        assertFalse(reverse.returning());
        assertEquals(3, reverse.arrivalChair());
        assertEquals(-1, playback.scene(1_719).stampedSeat());
        var scene = playback.scene(1_720);
        var skip = scene.skipEffect().orElseThrow();
        assertFalse(skip.clockwise());
        assertEquals(40, scene.stampedSeat());
        assertEquals(0, skip.nextChair());
        assertEquals(2, skip.targetChair());
    }

    private static ColorCardsTabletop threePlayer(boolean clockwise, int discard, CardColor color, CardKind kind, int number) {
        int count = discard == 1 ? 6 : 5;
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(90, discard, kind, number, color, false),
                List.of(new Hand(20, 0, Optional.empty(), count), new Hand(40, 2, Optional.empty(), 6),
                        new Hand(50, 3, Optional.empty(), count)),
                Optional.of(new PublicTurn(20, false, clockwise, 0, Optional.empty())));
    }

    @Test
    public void defenseReverseReboundsPenaltyAndDefenseSkipBypassesForward() {
        var playback = new TabletopPlayback();
        var s0 = fourPlayer(true, 6, 1, GREEN, DRAW_TWO, -1);
        var s1 = fourPlayer(false, 6, 2, GREEN, REVERSE, -1);
        var s2 = fourPlayer(false, 6, 3, GREEN, SKIP, -1);

        // 防御反转：席位 30（chair 1）将 +6 沿原路反弹回席位 20（chair 0）。
        playback.receive(s0, List.of(), 0);
        playback.receive(s1, List.of(new PublicAction(List.of(
                new Played(30, GREEN, REVERSE, -1),
                new Reversed(30, 20, false, true),
                new PenaltySent(30, 20, REVERSE, 6)))), 0);

        assertEquals(600, playback.sample(300).orElseThrow().durationMillis());
        var rev = playback.scene(600).reverseEffect().orElseThrow();
        assertTrue(rev.defense());
        assertFalse(rev.clockwise());
        assertEquals(1, rev.sourceChair());
        assertEquals(0, rev.targetChair());
        assertEquals(0.5f, rev.progress(), 1e-4f);

        // 紧随其后的 PenaltySent(via=REVERSE) 保持反弹指向弧线可见。
        var rebound = playback.scene(900).reverseEffect().orElseThrow();
        assertTrue(rebound.defense());
        assertEquals(1, rebound.sourceChair());
        assertEquals(0, rebound.targetChair());

        // 防御跳过：席位 20（chair 0）用跳过让 +6 绕过本席沿逆时针传给席位 50（chair 3）。
        playback.receive(s2, List.of(new PublicAction(List.of(
                new Played(20, GREEN, SKIP, -1),
                new PenaltySent(20, 50, SKIP, 6)))), 2_000);
        assertEquals(800, playback.sample(2_300).orElseThrow().durationMillis());
        var bypass = playback.scene(2_700).skipEffect().orElseThrow();
        assertTrue(bypass.bypass());
        assertEquals(-1, playback.scene(2_700).stampedSeat());
        assertEquals(6, bypass.amount());
        assertEquals(0, bypass.sourceChair());
        assertEquals(3, bypass.targetChair());
        assertEquals(0.5f, bypass.progress(), 1e-4f);
        assertTrue(playback.scene(3_100).skipEffect().isEmpty());
    }

    @Test
    public void pauseInterruptAndLateJoinRecoverDirectionWithoutReplayingTransientEffects() {
        var playback = new TabletopPlayback();
        var before = twoPlayer(7, 7, true, 1, RED, NUMBER, 5);
        var after = twoPlayer(6, 7, false, 2, RED, REVERSE, -1);
        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(
                new Played(20, RED, REVERSE, -1),
                new Reversed(20, 10, false, false),
                new BonusGranted(20)))), 0);
        assertTrue(playback.scene(500).reverseEffect().isPresent());

        // 暂停立即清理短暂翻转效果与奖励提示，同时保留最新方向快照（逆时针）。
        var paused = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PAUSED,
                after.piles(), after.hands(), after.turn());
        playback.receive(paused, List.of(), 550);
        var pausedScene = playback.scene(550);
        assertTrue(pausedScene.reverseEffect().isEmpty());
        assertTrue(pausedScene.skipEffect().isEmpty());
        assertTrue(pausedScene.bonusNotice().isEmpty());
        assertFalse(playback.latest().turn().orElseThrow().clockwise());

        // 中途加入仅同步最新方向状态，不补播历史翻转或跳过动画。
        var lateJoin = new TabletopPlayback();
        lateJoin.receive(after, List.of(), 1_000);
        assertFalse(lateJoin.latest().turn().orElseThrow().clockwise());
        assertTrue(lateJoin.scene(1_000).reverseEffect().isEmpty());
        assertTrue(lateJoin.scene(1_000).skipEffect().isEmpty());
        assertTrue(lateJoin.scene(1_000).bonusNotice().isEmpty());

        // interrupt 也彻底清理。
        playback.receive(after, List.of(), 1_100);
        playback.receive(twoPlayer(6, 8, false, 2, RED, REVERSE, -1),
                List.of(new PublicAction(List.of(new Drew(10, 1)))), 1_100);
        playback.interrupt();
        assertTrue(playback.scene(1_150).flights().isEmpty());
    }

    private static ColorCardsTabletop twoPlayer(int countA, int countB, boolean clockwise, int discard,
                                                CardColor color, CardKind kind, int number) {
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(100, discard, kind, number, color, false),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), countA),
                        new Hand(10, 2, Optional.of(new UUID(2, 2)), countB)),
                Optional.of(new PublicTurn(20, false, clockwise, 0, Optional.empty())));
    }

    private static ColorCardsTabletop fourPlayer(boolean clockwise, int penalty, int discard,
                                                 CardColor color, CardKind kind, int number) {
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(90, discard, kind, number, color, false),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 6),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), 6),
                        new Hand(40, 2, Optional.of(new UUID(1, 3)), 6),
                        new Hand(50, 3, Optional.of(new UUID(1, 4)), 6)),
                Optional.of(new PublicTurn(20, false, clockwise, penalty, Optional.empty())));
    }
}
