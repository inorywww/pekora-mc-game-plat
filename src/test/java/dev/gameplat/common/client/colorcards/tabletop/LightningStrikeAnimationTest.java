package dev.gameplat.common.client.colorcards.tabletop;

import dev.gameplat.common.client.colorcards.tabletop.TabletopScene.StrikeOutcome;
import dev.gameplat.common.game.colorcards.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.CardEffect.ShieldUse;
import dev.gameplat.engine.games.colorcards.CardEffect.Shielded;
import dev.gameplat.engine.games.colorcards.LightningEffect.Accepted;
import dev.gameplat.engine.games.colorcards.LightningEffect.Checked;
import dev.gameplat.engine.games.colorcards.LightningEffect.Passed;
import dev.gameplat.engine.games.colorcards.PublicAction;
import dev.gameplat.engine.games.colorcards.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.PublicPiles;
import dev.gameplat.engine.games.colorcards.PublicTurn;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import net.minecraft.core.Direction;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class LightningStrikeAnimationTest {
    private static final UUID TABLE_ID = new UUID(52, 27);
    private static final UUID ROUND_ID = new UUID(52, 270);

    @Test
    public void dualColorCheckRingReproducesServerResultOver500msForMissAndHit() {
        var playback = new TabletopPlayback();
        var sBefore = playing(20, 4, 80, 2, RED, DRAW_TWO, -1, Optional.empty());
        var sMiss = playing(30, 4, 80, 2, RED, DRAW_TWO, -1,
                Optional.of(new PublicTurn.Bolt(3, RED, false)));

        // 1) 未中：外环 RED、内环服务端随机色 BLUE，精确 500ms，未中不调暗并存普通惩罚。
        playback.receive(sBefore, List.of(), 0);
        playback.receive(sMiss, List.of(new PublicAction(List.of(
                new Passed(20, 30, true, 2),
                new Checked(30, RED, BLUE, 3)))), 0);

        assertEquals(500, playback.sample(400).orElseThrow().durationMillis());
        var missMid = playback.scene(650);
        var missCheck = missMid.lightningCheck().orElseThrow();
        assertEquals(1, missCheck.chair());
        assertEquals(RED, missCheck.targetColor());
        assertEquals(BLUE, missCheck.rolledColor());
        assertEquals(3, missCheck.powerAfter());
        assertFalse(missCheck.hit());
        assertEquals(0.5f, missCheck.progress(), 1e-4f);
        assertFalse("未中不应调暗普通惩罚", TabletopRenderer.isOrdinaryPenaltyDimmed(missMid));
        assertTrue(playback.scene(900).lightningCheck().isEmpty());

        // 2) 命中：外环与内环同为 RED，500ms 判定后半段揭晓命中并调暗并存普通惩罚，结束后保持等待防御暗态。
        var sHit = playing(20, 4, 80, 2, RED, DRAW_TWO, -1,
                Optional.of(new PublicTurn.Bolt(3, RED, true)));
        playback.receive(sHit, List.of(new PublicAction(List.of(
                new Passed(30, 20, true, 3),
                new Checked(20, RED, RED, 3)))), 1_000);

        var hitEarly = playback.scene(1_550);
        assertTrue(hitEarly.lightningCheck().orElseThrow().hit());
        assertFalse("揭晓前尚未进入命中调暗态",
                TabletopRenderer.isOrdinaryPenaltyDimmed(hitEarly));

        var hitLate = playback.scene(1_750);
        var hitCheck = hitLate.lightningCheck().orElseThrow();
        assertEquals(0, hitCheck.chair());
        assertEquals(RED, hitCheck.targetColor());
        assertEquals(RED, hitCheck.rolledColor());
        assertTrue(hitCheck.hit());
        assertTrue("揭晓命中后立刻调暗并存普通惩罚",
                TabletopRenderer.isOrdinaryPenaltyDimmed(hitLate));

        var waitingDefense = playback.scene(1_950);
        assertTrue(waitingDefense.lightningCheck().isEmpty());
        assertTrue(waitingDefense.lightning().orElseThrow().hit());
        assertTrue("等待防御期间普通惩罚保持调暗",
                TabletopRenderer.isOrdinaryPenaltyDimmed(waitingDefense));
    }

    @Test
    public void shieldDefenseEmitsShieldBlockedStrikeAndRestoresOrdinaryPenaltyBrightness() {
        var playback = new TabletopPlayback();
        var hitBolt = Optional.of(new PublicTurn.Bolt(4, BLUE, true));
        var before = playing(30, 4, 80, 2, BLUE, DRAW_TWO, -1, hitBolt);
        var after = playing(30, 4, 80, 3, BLUE, DRAW_TWO, -1, Optional.empty());

        playback.receive(before, List.of(), 0);
        assertTrue("等待防雷时并存普通惩罚先调暗",
                TabletopRenderer.isOrdinaryPenaltyDimmed(playback.scene(0)));

        playback.receive(after, List.of(new PublicAction(List.of(
                new Played(30, NONE, SHIELD, -1),
                new Shielded(30, ShieldUse.LIGHTNING)))), 0);

        // 300..900ms：600ms 蓝白护盾弧面与击盾电弧同步呈现，不盖顶，普通惩罚保持调暗。
        var blocking = playback.scene(600);
        assertEquals(ShieldUse.LIGHTNING, blocking.shieldEffect().orElseThrow().use());
        var strike = blocking.lightningStrike().orElseThrow();
        assertEquals(1, strike.chair());
        assertEquals(StrikeOutcome.SHIELD_BLOCKED, strike.outcome());
        assertEquals(4, strike.power());
        assertEquals(0, strike.actualDraw());
        assertEquals(0.5f, strike.progress(), 1e-4f);
        assertEquals(DRAW_TWO, blocking.piles().kind());
        assertEquals(BLUE, blocking.piles().faceColor());
        assertTrue("击盾演出期间普通惩罚仍保持调暗",
                TabletopRenderer.isOrdinaryPenaltyDimmed(blocking));

        // 900ms 后击盾完成，雷球消散，轮到处理普通惩罚 +4 并恢复满亮。
        var afterBlock = playback.scene(900);
        assertTrue(afterBlock.shieldEffect().isEmpty());
        assertTrue(afterBlock.lightningStrike().isEmpty());
        assertTrue(afterBlock.lightning().isEmpty());
        assertEquals(4, playback.latest().turn().orElseThrow().penalty());
        assertFalse("挡雷结束后轮到普通惩罚，亮度立即恢复",
                TabletopRenderer.isOrdinaryPenaltyDimmed(afterBlock));

        // 校验击盾与落雷终点空间分离且均在 1.75 格渲染上界内。
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        var shieldPt = TabletopEffects.strikeTarget(layout, strike);
        var handPt = TabletopEffects.strikeTarget(layout,
                new TabletopScene.LightningStrike(1, StrikeOutcome.HAND_STRIKE, 4, 4, 0.5f));
        assertTrue("击盾落点应在盾面高处、落雷点应在手牌前方桌面", shieldPt.y - handPt.y > 0.25);
        assertTrue(shieldPt.y < 1.70);
    }

    @Test
    public void acceptedLightningEmitsHandStrikeBeforeActualPenaltyDrawAndRestoresOrdinaryPenalty() {
        // 牌堆仅剩 2 张不足额场景：账面雷击威力 4，实际罚摸 2 张，并存普通惩罚 +2 先调暗后恢复满亮。
        var playback = new TabletopPlayback();
        var hitBolt = Optional.of(new PublicTurn.Bolt(4, GREEN, true));
        var before = playing(30, 2, 2, 1, GREEN, DRAW_TWO, -1, hitBolt);
        var after = playing(30, 2, 0, 1, GREEN, DRAW_TWO, -1, Optional.empty());

        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(
                new Accepted(30, 4),
                new Drew(30, 2)))), 0);

        // 0..400ms：手牌前方落雷电弧（actualDraw=2），雷球释放消散，普通惩罚保持调暗。
        assertEquals(400, playback.sample(0).orElseThrow().durationMillis());
        var striking = playback.scene(200);
        var strike = striking.lightningStrike().orElseThrow();
        assertEquals(1, strike.chair());
        assertEquals(StrikeOutcome.HAND_STRIKE, strike.outcome());
        assertEquals(4, strike.power());
        assertEquals(2, strike.actualDraw());
        assertEquals(0.5f, strike.progress(), 1e-4f);
        assertTrue(striking.lightning().isEmpty());
        assertTrue("落雷期间普通惩罚保持调暗",
                TabletopRenderer.isOrdinaryPenaltyDimmed(striking));

        // 400..800ms：衔接实际罚摸 2 张飞牌与 +2 提示。
        var drawing = playback.scene(550);
        assertTrue(drawing.lightningStrike().isEmpty());
        assertFalse(drawing.flights().isEmpty());
        assertEquals(2, drawing.drawNotice().orElseThrow().count());

        // 800ms 后闪电罚摸完毕，轮到处理普通惩罚 +2，恢复满亮。
        var resolved = playback.scene(850);
        assertTrue(resolved.lightningStrike().isEmpty());
        assertTrue(resolved.flights().isEmpty());
        assertEquals(2, playback.latest().turn().orElseThrow().penalty());
        assertFalse("闪电罚摸完成后普通惩罚恢复满亮",
                TabletopRenderer.isOrdinaryPenaltyDimmed(resolved));
    }

    @Test
    public void pauseInterruptAndLateJoinClearLightningCheckAndStrike() {
        var before = playing(30, 2, 80, 2, RED, DRAW_TWO, -1,
                Optional.of(new PublicTurn.Bolt(4, RED, true)));
        var after = playing(30, 2, 76, 2, RED, DRAW_TWO, -1, Optional.empty());

        // 迟加入不重播落雷或判定环。
        var lateJoin = new TabletopPlayback();
        lateJoin.receive(after, List.of(), 2_000);
        var lateScene = lateJoin.scene(2_000);
        assertTrue(lateScene.lightningCheck().isEmpty());
        assertTrue(lateScene.lightningStrike().isEmpty());
        assertFalse(TabletopRenderer.isOrdinaryPenaltyDimmed(lateScene));

        // 落雷中途暂停：立即清空电弧并恢复权威状态。
        var playback = new TabletopPlayback();
        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(
                new Accepted(30, 4),
                new Drew(30, 4)))), 0);
        assertTrue(playback.scene(200).lightningStrike().isPresent());

        var paused = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PAUSED,
                after.piles(), after.hands(), after.turn());
        playback.receive(paused, List.of(), 250);
        var pausedScene = playback.scene(250);
        assertTrue(pausedScene.lightningStrike().isEmpty());
        assertTrue(pausedScene.lightningCheck().isEmpty());

        // 判定中途中断：清空双色判定环。
        var interrupting = new TabletopPlayback();
        interrupting.receive(playing(20, 0, 80, 2, RED, NUMBER, 5, Optional.empty()), List.of(), 0);
        interrupting.receive(before, List.of(new PublicAction(List.of(
                new Checked(30, RED, RED, 4)))), 0);
        assertTrue(interrupting.scene(200).lightningCheck().isPresent());
        interrupting.interrupt();
        assertTrue(interrupting.scene(250).lightningCheck().isEmpty());
    }

    private static ColorCardsTabletop playing(int actingSeat, int penalty, int stock, int discard,
                                              CardColor faceColor, CardKind kind, int number,
                                              Optional<PublicTurn.Bolt> bolt) {
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(stock, discard, kind, number, faceColor, false),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 5),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), 5)),
                Optional.of(new PublicTurn(actingSeat, false, true, penalty, bolt)));
    }
}
