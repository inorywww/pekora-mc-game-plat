package dev.gameplat.common.client.colorcards.tabletop.render;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyPhase;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ColorChosen;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltyAccepted;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltySent;
import dev.gameplat.engine.games.colorcards.event.CardEffect.Reversed;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Recycled;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class PenaltyAnimationTest {
    private static final UUID TABLE_ID = new UUID(52, 23);
    private static final UUID ROUND_ID = new UUID(52, 230);

    @Test
    public void penaltyTiersEscalateDangerColorWithPulseAt6RingAt10AndCapAt12() {
        int[] tiers = {2, 4, 6, 8, 10, 12};
        var colors = new HashSet<Integer>();
        int prevGb = Integer.MAX_VALUE;
        for (int amount : tiers) {
            var style = PenaltyStyle.of(amount);
            assertEquals(amount, style.amount());
            assertTrue("各档危险色应互不相同", colors.add(style.rgb()));
            int g = (style.rgb() >> 8) & 0xFF;
            int b = style.rgb() & 0xFF;
            assertTrue("危险色应随张数逐步加深至红色", g + b < prevGb);
            prevGb = g + b;

            assertEquals(amount >= 6, style.pulsing());
            assertEquals(amount >= 10, style.energyRing());
            assertEquals(amount == 12, style.capped());

            // 暂停时脉动冻结为 1.0；未暂停时 +6 起产生 > 1.0 的脉动放大。
            assertEquals(1.0f, style.pulseScale(150L, true), 1e-4f);
            if (amount < 6) {
                assertEquals(1.0f, style.pulseScale(150L, false), 1e-4f);
                assertEquals("+" + amount, PenaltyRenderer.penaltyLabel(style).getString());
            } else {
                assertTrue(style.pulseScale(120L, false) > 1.0f);
            }
            if (amount == 12) {
                var content = (TranslatableContents) PenaltyRenderer.penaltyLabel(style).getContents();
                assertEquals("gui.pekora_game_plat.color_cards.penalty_capped", content.getKey());
                assertArrayEquals(new Object[]{12}, content.getArgs());
            }
        }
        assertThrows(IllegalArgumentException.class, () -> PenaltyStyle.of(0));
    }

    @Test
    public void stackingPenaltyMergesAndTransfersAcrossTiersUpTo12() {
        var playback = new TabletopPlayback();
        var s0 = fourPlayer(20, 0, 100, 1, RED, NUMBER, 5);
        var s1 = fourPlayer(30, 2, 100, 2, RED, DRAW_TWO, -1);
        var s2 = fourPlayer(40, 6, 100, 3, GREEN, WILD_DRAW_FOUR, -1);
        var s3 = fourPlayer(50, 10, 100, 4, BLUE, WILD_DRAW_FOUR, -1);
        var s4 = fourPlayer(20, 12, 100, 5, BLUE, DRAW_TWO, -1);
        var s5 = fourPlayer(50, 12, 100, 6, BLUE, REVERSE, -1);
        var s6 = fourPlayer(40, 12, 100, 7, BLUE, SKIP, -1);

        // 1) 初始 +2：非叠加，从 chair 0 传至 chair 1。
        playback.receive(s0, List.of(), 0);
        playback.receive(s1, List.of(new PublicAction(List.of(
                new Played(20, RED, DRAW_TWO, -1),
                new PenaltySent(20, 30, DRAW_TWO, 2)))), 0);
        var p2 = playback.scene(500).penaltyEffect().orElseThrow();
        assertEquals(PenaltyPhase.SEND, p2.phase());
        assertFalse(p2.stacked());
        assertEquals(0, p2.previousAmount());
        assertEquals(2, p2.amount());
        assertEquals(0, p2.sourceChair());
        assertEquals(1, p2.targetChair());
        assertFalse(p2.style().pulsing());

        // 2) 叠加 +4 -> +6：合并放大并启用脉动。
        playback.receive(s2, List.of(new PublicAction(List.of(
                new Played(30, NONE, WILD_DRAW_FOUR, -1),
                new ColorChosen(30, GREEN),
                new PenaltySent(30, 40, WILD_DRAW_FOUR, 6)))), 1_000);
        // 300ms 飞牌 + 400ms 选色 -> 1700ms 起播放 PenaltySent。
        var spreading = playback.scene(1_500);
        assertTrue(spreading.colorSpread().isPresent());
        assertEquals(30, spreading.indicators().penaltySeat());
        assertEquals(2, spreading.indicators().penalty());
        var p6 = playback.scene(1_900).penaltyEffect().orElseThrow();
        assertTrue(p6.stacked());
        assertEquals(2, p6.previousAmount());
        assertEquals(6, p6.amount());
        assertTrue(p6.style().pulsing());
        assertFalse(p6.style().energyRing());

        // 3) 叠加 +4 -> +10：启用能量环。
        playback.receive(s3, List.of(new PublicAction(List.of(
                new Played(40, NONE, WILD_DRAW_FOUR, -1),
                new ColorChosen(40, BLUE),
                new PenaltySent(40, 50, WILD_DRAW_FOUR, 10)))), 3_000);
        var p10 = playback.scene(3_900).penaltyEffect().orElseThrow();
        assertTrue(p10.stacked());
        assertEquals(6, p10.previousAmount());
        assertEquals(10, p10.amount());
        assertTrue(p10.style().energyRing());
        assertFalse(p10.style().capped());

        // 4) 叠加 +2 -> +12：封顶。
        playback.receive(s4, List.of(new PublicAction(List.of(
                new Played(50, BLUE, DRAW_TWO, -1),
                new PenaltySent(50, 20, DRAW_TWO, 12)))), 5_000);
        var p12 = playback.scene(5_500).penaltyEffect().orElseThrow();
        assertTrue(p12.stacked());
        assertEquals(10, p12.previousAmount());
        assertEquals(12, p12.amount());
        assertTrue(p12.style().capped());

        // 5) 封顶 +12 仍可通过防御反转反弹与防御跳过绕行传递，不额外叠加。
        playback.receive(s5, List.of(new PublicAction(List.of(
                new Played(20, BLUE, REVERSE, -1),
                new Reversed(20, 50, false, true),
                new PenaltySent(20, 50, REVERSE, 12)))), 6_000);
        var rebound = playback.scene(7_000);
        assertFalse(rebound.penaltyEffect().orElseThrow().stacked());
        assertEquals(12, rebound.penaltyEffect().orElseThrow().amount());
        assertTrue(rebound.reverseEffect().orElseThrow().defense());

        playback.receive(s6, List.of(new PublicAction(List.of(
                new Played(50, BLUE, SKIP, -1),
                new PenaltySent(50, 40, SKIP, 12)))), 8_000);
        var bypass = playback.scene(8_600);
        assertFalse(bypass.penaltyEffect().orElseThrow().stacked());
        assertEquals(12, bypass.penaltyEffect().orElseThrow().amount());
        assertTrue(bypass.skipEffect().orElseThrow().bypass());
    }

    @Test
    public void acceptingPenaltyConvergesToStockAndDrivesActualDrawCountIncludingShortfall() {
        // 情况 A：足额接受 +6，400ms 收拢进摸牌堆后紧接 6 张罚摸飞牌。
        var p1 = new TabletopPlayback();
        var b1 = fourPlayer(20, 6, 40, 2, RED, DRAW_TWO, -1);
        var a1 = fourPlayer(30, 0, 34, 2, RED, DRAW_TWO, -1);
        p1.receive(b1, List.of(), 0);
        p1.receive(a1, List.of(new PublicAction(List.of(
                new PenaltyAccepted(20, 6), new Drew(20, 6)))), 0);

        var converge = p1.scene(200).penaltyEffect().orElseThrow();
        assertEquals(PenaltyPhase.ACCEPT, converge.phase());
        assertEquals(0, converge.sourceChair());
        assertEquals(6, converge.amount());
        assertEquals(6, converge.actualDraw());
        assertEquals(0.5f, converge.progress(), 1e-4f);
        assertTrue(p1.scene(200).flights().isEmpty());

        var drawing = p1.scene(500);
        assertTrue(drawing.penaltyEffect().isEmpty());
        assertFalse(drawing.flights().isEmpty());
        assertEquals(6, drawing.drawNotice().orElseThrow().count());

        // 情况 B：账面 +12 但牌堆仅 2 张 + 可回收弃牌 3 张 = 实际仅摸 5 张（跨洗牌）。
        var p2 = new TabletopPlayback();
        var b2 = fourPlayer(20, 12, 2, 4, RED, DRAW_TWO, -1);
        var a2 = fourPlayer(30, 0, 0, 1, RED, DRAW_TWO, -1);
        p2.receive(b2, List.of(), 0);
        p2.receive(a2, List.of(new PublicAction(List.of(
                new PenaltyAccepted(20, 12), new Drew(20, 2), new Recycled(3), new Drew(20, 3)))), 0);

        var shortConverge = p2.scene(200).penaltyEffect().orElseThrow();
        assertEquals(PenaltyPhase.ACCEPT, shortConverge.phase());
        assertEquals(12, shortConverge.amount());
        assertEquals(5, shortConverge.actualDraw());
        assertTrue(shortConverge.style().capped());
        assertEquals(5, p2.scene(450).drawNotice().orElseThrow().count());

        // 情况 C：无牌可摸（账面 +4，实际 0 张），仅收拢后直接结束不飞假牌。
        var p3 = new TabletopPlayback();
        var b3 = fourPlayer(20, 4, 0, 1, RED, DRAW_TWO, -1);
        var a3 = fourPlayer(30, 0, 0, 1, RED, DRAW_TWO, -1);
        p3.receive(b3, List.of(), 0);
        p3.receive(a3, List.of(new PublicAction(List.of(new PenaltyAccepted(20, 4)))), 0);
        assertEquals(0, p3.scene(200).penaltyEffect().orElseThrow().actualDraw());
        assertTrue(p3.scene(400).penaltyEffect().isEmpty());
        assertTrue(p3.scene(400).flights().isEmpty());
    }

    @Test
    public void pauseInterruptAndLateJoinClearTransientEffectWhileRetainingAuthoritativePenalty() {
        var playback = new TabletopPlayback();
        var b = fourPlayer(20, 4, 40, 1, RED, DRAW_TWO, -1);
        var a = fourPlayer(30, 8, 40, 2, RED, WILD_DRAW_FOUR, -1);
        playback.receive(b, List.of(), 0);
        playback.receive(a, List.of(new PublicAction(List.of(
                new Played(20, NONE, WILD_DRAW_FOUR, -1),
                new ColorChosen(20, RED),
                new PenaltySent(20, 30, WILD_DRAW_FOUR, 8)))), 0);
        assertTrue(playback.scene(850).penaltyEffect().isPresent());

        var paused = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PAUSED, a.piles(), a.hands(), a.turn());
        playback.receive(paused, List.of(), 900);
        assertTrue(playback.scene(900).penaltyEffect().isEmpty());
        assertEquals(8, playback.latest().turn().orElseThrow().penalty());

        var lateJoin = new TabletopPlayback();
        lateJoin.receive(a, List.of(), 1_000);
        assertTrue(lateJoin.scene(1_000).penaltyEffect().isEmpty());
        assertEquals(8, lateJoin.latest().turn().orElseThrow().penalty());
    }

    private static ColorCardsTabletop fourPlayer(int actingSeat, int penalty, int stock, int discard,
                                                 CardColor color, CardKind kind, int number) {
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(stock, discard, kind, number, color, false),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 6),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), 6),
                        new Hand(40, 2, Optional.of(new UUID(1, 3)), 6),
                        new Hand(50, 3, Optional.of(new UUID(1, 4)), 6)),
                Optional.of(new PublicTurn(actingSeat, false, true, penalty, Optional.empty())));
    }
}
