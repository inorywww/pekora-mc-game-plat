package dev.gameplat.common.client.colorcards.tabletop.effects;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ShieldUse;
import dev.gameplat.engine.games.colorcards.event.CardEffect.Shielded;
import dev.gameplat.engine.games.colorcards.event.CardEffect.Skipped;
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

public class ShieldAnimationTest {
    private static final UUID TABLE_ID = new UUID(52, 25);
    private static final UUID ROUND_ID = new UUID(52, 250);

    @Test
    public void activeShieldClearsColorToFreeMatchAndPreservesLightning() {
        var playback = new TabletopPlayback();
        var bolt = Optional.of(new PublicTurn.Bolt(4, RED, false));
        var before = playing(20, 0, 2, RED, NUMBER, 7, bolt);
        var after = playing(30, 0, 3, NONE, SHIELD, -1, bolt);

        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(
                new Played(20, NONE, SHIELD, -1),
                new Shielded(20, ShieldUse.ACTIVE)))), 0);

        // 0..300ms：护盾飞向中央，旧顶牌尚未替换，护盾特效尚未开始。
        var flying = playback.scene(150);
        assertEquals(1, flying.flights().size());
        assertEquals(RED, flying.piles().faceColor());
        assertEquals(NUMBER, flying.piles().kind());
        assertTrue(flying.shieldEffect().isEmpty());

        // 300..900ms：精确 600ms 主动护盾清色波纹，顶牌为护盾且清空颜色（自由接色），闪电判定色/状态原样保留。
        assertEquals(600, playback.sample(300).orElseThrow().durationMillis());
        var active = playback.scene(600);
        var shield = active.shieldEffect().orElseThrow();
        assertEquals(0, shield.chair());
        assertEquals(ShieldUse.ACTIVE, shield.use());
        assertEquals(0.5f, shield.progress(), 1e-4f);
        assertEquals(SHIELD, active.piles().kind());
        assertEquals(NONE, active.piles().faceColor());
        assertEquals(3, active.piles().discardSize());
        assertEquals(bolt, playback.latest().turn().orElseThrow().bolt());

        // 900ms 后清色波纹结束，不残留任何短暂效果。
        var done = playback.scene(900);
        assertTrue(done.shieldEffect().isEmpty());
        assertEquals(SHIELD, done.piles().kind());
        assertEquals(NONE, done.piles().faceColor());
    }

    @Test
    public void ordinaryDefenseShieldInheritsColorClearsPenaltyAndPreservesLightning() {
        var playback = new TabletopPlayback();
        var bolt = Optional.of(new PublicTurn.Bolt(4, RED, false));
        var before = playing(30, 4, 2, RED, DRAW_TWO, -1, bolt);
        var after = playing(20, 0, 3, RED, SHIELD, -1, bolt);

        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(
                new Played(30, NONE, SHIELD, -1),
                new Shielded(30, ShieldUse.ORDINARY)))), 0);

        // 300..900ms：防御席 1 撑起 600ms 蓝白弧面，顶牌为护盾且沿用底色 RED，同时未误消场上闪电。
        assertEquals(600, playback.sample(300).orElseThrow().durationMillis());
        var mid = playback.scene(600);
        var shield = mid.shieldEffect().orElseThrow();
        assertEquals(1, shield.chair());
        assertEquals(ShieldUse.ORDINARY, shield.use());
        assertEquals(0.5f, shield.progress(), 1e-4f);
        assertEquals(SHIELD, mid.piles().kind());
        assertEquals(RED, mid.piles().faceColor());
        assertEquals(0, playback.latest().turn().orElseThrow().penalty());
        assertEquals(bolt, playback.latest().turn().orElseThrow().bolt());

        // 同批次紧跟下一席出牌时（alignTop 不覆盖），普通防御护盾阶段仍必须沿用底色而非变为 NONE。
        var batchPlayback = new TabletopPlayback();
        var afterFollowUp = playing(30, 0, 4, RED, NUMBER, 5, bolt);
        batchPlayback.receive(before, List.of(), 0);
        batchPlayback.receive(afterFollowUp, List.of(
                new PublicAction(List.of(new Played(30, NONE, SHIELD, -1), new Shielded(30, ShieldUse.ORDINARY))),
                new PublicAction(List.of(new Played(20, RED, NUMBER, 5)))), 0);
        var chainedMid = batchPlayback.scene(600);
        assertEquals(ShieldUse.ORDINARY, chainedMid.shieldEffect().orElseThrow().use());
        assertEquals(SHIELD, chainedMid.piles().kind());
        assertEquals(RED, chainedMid.piles().faceColor());
    }

    @Test
    public void lightningDefenseShieldDoesNotReplaceTopAndPreservesCoexistingOrdinaryPenalty() {
        var playback = new TabletopPlayback();
        var hitBolt = Optional.of(new PublicTurn.Bolt(4, BLUE, true));
        // 双重惩罚并存：普通惩罚 +4 与命中闪电同时落在席 30（椅位 1），原顶牌为蓝色 +2。
        var before = playing(30, 4, 2, BLUE, DRAW_TWO, -1, hitBolt);
        var after = playing(30, 4, 3, BLUE, DRAW_TWO, -1, Optional.empty());

        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(
                new Played(30, NONE, SHIELD, -1),
                new Shielded(30, ShieldUse.LIGHTNING)))), 0);

        // 300..900ms：600ms 挡闪电防御弧面，顶牌保持原蓝色 +2 不被护盾盖顶，普通惩罚 +4 仍完好保留。
        assertEquals(600, playback.sample(300).orElseThrow().durationMillis());
        var mid = playback.scene(600);
        var shield = mid.shieldEffect().orElseThrow();
        assertEquals(1, shield.chair());
        assertEquals(ShieldUse.LIGHTNING, shield.use());
        assertEquals(0.5f, shield.progress(), 1e-4f);
        assertEquals(DRAW_TWO, mid.piles().kind());
        assertEquals(BLUE, mid.piles().faceColor());
        assertEquals(3, mid.piles().discardSize());
        assertEquals(4, playback.latest().turn().orElseThrow().penalty());
        assertTrue(playback.latest().turn().orElseThrow().bolt().isEmpty());

        // 同批次紧跟延迟跳过或下一张出牌时，挡闪电阶段依然严守不盖顶且按序衔接到后续效果。
        var deferredPlayback = new TabletopPlayback();
        var afterSkipped = playing(20, 4, 4, GREEN, NUMBER, 8, Optional.empty());
        deferredPlayback.receive(before, List.of(), 0);
        deferredPlayback.receive(afterSkipped, List.of(
                new PublicAction(List.of(
                        new Played(30, NONE, SHIELD, -1),
                        new Shielded(30, ShieldUse.LIGHTNING),
                        new Skipped(20, 30))),
                new PublicAction(List.of(new Played(20, GREEN, NUMBER, 8)))), 0);

        var duringShield = deferredPlayback.scene(600);
        assertEquals(ShieldUse.LIGHTNING, duringShield.shieldEffect().orElseThrow().use());
        assertEquals(DRAW_TWO, duringShield.piles().kind());
        assertEquals(BLUE, duringShield.piles().faceColor());
        assertTrue(duringShield.skipEffect().isEmpty());

        var duringSkip = deferredPlayback.scene(1_100);
        assertTrue(duringSkip.shieldEffect().isEmpty());
        assertEquals(1, duringSkip.skipEffect().orElseThrow().targetChair());
        assertEquals(DRAW_TWO, duringSkip.piles().kind());
        assertEquals(BLUE, duringSkip.piles().faceColor());
    }

    @Test
    public void pauseInterruptAndLateJoinClearTransientShieldEffect() {
        var before = playing(30, 2, 2, YELLOW, DRAW_TWO, -1, Optional.empty());
        var after = playing(20, 0, 3, YELLOW, SHIELD, -1, Optional.empty());

        // 迟加入不重播护盾弧面，直接展示沿用底色的最终顶牌。
        var lateJoin = new TabletopPlayback();
        lateJoin.receive(after, List.of(), 1_000);
        var lateScene = lateJoin.scene(1_000);
        assertTrue(lateScene.shieldEffect().isEmpty());
        assertEquals(SHIELD, lateScene.piles().kind());
        assertEquals(YELLOW, lateScene.piles().faceColor());

        // 播放中途暂停：立即清空防御弧面并呈现最终权威快照。
        var playback = new TabletopPlayback();
        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(
                new Played(30, NONE, SHIELD, -1),
                new Shielded(30, ShieldUse.ORDINARY)))), 0);
        assertTrue(playback.scene(500).shieldEffect().isPresent());

        var paused = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PAUSED,
                after.piles(), after.hands(), after.turn());
        playback.receive(paused, List.of(), 550);
        var pausedScene = playback.scene(550);
        assertTrue(pausedScene.shieldEffect().isEmpty());
        assertEquals(SHIELD, pausedScene.piles().kind());
        assertEquals(YELLOW, pausedScene.piles().faceColor());

        // 中断同样清理护盾弧面。
        var interrupted = new TabletopPlayback();
        interrupted.receive(before, List.of(), 0);
        interrupted.receive(after, List.of(new PublicAction(List.of(
                new Played(30, NONE, SHIELD, -1),
                new Shielded(30, ShieldUse.ORDINARY)))), 0);
        assertTrue(interrupted.scene(500).shieldEffect().isPresent());
        interrupted.interrupt();
        assertTrue(interrupted.scene(550).shieldEffect().isEmpty());
    }

    private static ColorCardsTabletop playing(int actingSeat, int penalty, int discard,
                                              CardColor faceColor, CardKind kind, int number,
                                              Optional<PublicTurn.Bolt> bolt) {
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(90, discard, kind, number, faceColor, false),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 5),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), 5)),
                Optional.of(new PublicTurn(actingSeat, false, true, penalty, bolt)));
    }
}
