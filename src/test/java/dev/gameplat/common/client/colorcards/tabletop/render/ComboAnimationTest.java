package dev.gameplat.common.client.colorcards.tabletop.render;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandArrival;
import dev.gameplat.common.client.colorcards.hand.HandDeparture;
import dev.gameplat.common.client.colorcards.hand.HandReorder;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.ComboKind;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.AnnouncedOne;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.NUMBER;
import static org.junit.Assert.*;

public class ComboAnimationTest {
    private static final UUID TABLE_ID = new UUID(52, 19);
    private static final UUID ROUND_ID = new UUID(52, 190);
    private static final UUID PLAYER_A = new UUID(1, 1);
    private static final UUID PLAYER_B = new UUID(2, 2);

    @Test
    public void fiveCardStraightLandsEvery80msFinishesAround600msAndLastCardCoversTop() {
        var playback = new TabletopPlayback();
        var before = view(7, 7, 107, 1, RED, 2);
        var after = view(2, 7, 107, 6, RED, 7);
        var fiveStraight = new PublicAction(List.of(
                new Played(20, RED, NUMBER, 3),
                new Played(20, RED, NUMBER, 4),
                new Played(20, RED, NUMBER, 5),
                new Played(20, RED, NUMBER, 6),
                new Played(20, RED, NUMBER, 7)));

        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(fiveStraight), 0);

        // 五张组合总飞行时长 = 300 + 4 * 80 = 620ms（约 0.6 秒）。
        assertEquals(620, playback.sample(0).orElseThrow().durationMillis());

        // 每 80ms 依次起飞（0/80/160/240/320ms）：299ms 时前 4 张在空中且旧顶牌红 2 未变，320ms 时第 5 张起飞。
        assertEquals(1, playback.scene(0).flights().size());
        assertEquals(2, playback.scene(80).flights().size());
        assertEquals(4, playback.scene(299).flights().size());
        assertEquals(2, playback.scene(299).piles().number());
        assertEquals(1, playback.scene(299).piles().discardSize());
        assertEquals(4, playback.scene(320).flights().size());

        // 按提交顺序每 80ms 依次落牌盖顶：300 -> 3, 380 -> 4, 460 -> 5, 540 -> 6, 620 -> 7。
        int[] expectedNumbers = {3, 4, 5, 6, 7};
        int[] expectedFlights = {3, 3, 2, 1, 0};
        for (int i = 0; i < expectedNumbers.length; i++) {
            long landAt = 300L + i * 80L;
            var scene = playback.scene(landAt);
            assertEquals(expectedNumbers[i], scene.piles().number());
            assertEquals(2 + i, scene.piles().discardSize());
            assertEquals(expectedFlights[i], scene.flights().size());
        }

        // 末张红 7 盖顶后，公共组合提示继续停留至 1500ms（前 1200ms 满亮、后 300ms 淡出）。
        var at620 = playback.scene(620);
        assertTrue(at620.flights().isEmpty());
        assertEquals(7, at620.piles().number());
        var notice = at620.comboNotice().orElseThrow();
        assertEquals(ComboKind.STRAIGHT, notice.kind());
        assertEquals(3, notice.firstNumber());
        assertEquals(7, notice.lastNumber());
        assertEquals(5, notice.count());
        assertEquals(RED, notice.finalColor());
        assertEquals(1.0f, notice.alpha(), 1e-4f);

        var label = (TranslatableContents) NoticeRenderer.comboLabel(notice).getContents();
        assertEquals("gui.pekora_game_plat.color_cards.combo_straight", label.getKey());
        assertArrayEquals(new Object[]{3, 7, 5}, label.getArgs());

        assertEquals(1.0f, playback.scene(1_200).comboNotice().orElseThrow().alpha(), 1e-4f);
        assertEquals(0.5f, playback.scene(1_350).comboNotice().orElseThrow().alpha(), 1e-4f);
        assertTrue(playback.scene(1_500).comboNotice().isEmpty());
    }

    @Test
    public void descendingStraightUsesOrderedLanesAndOnlyFinalContactScattersLeaves() {
        var playback = new TabletopPlayback();
        playback.receive(view(7, 7, 1, 107, RED, 9), List.of(), 0);
        var straight = new PublicAction(List.of(
                new Played(20, RED, NUMBER, 7), new Played(20, RED, NUMBER, 6),
                new Played(20, RED, NUMBER, 5), new Played(20, RED, NUMBER, 4),
                new Played(20, RED, NUMBER, 3)));
        playback.receive(view(2, 7, 1, 112, RED, 3), List.of(straight), 1000);
        assertEquals(0, playback.impact(1239).strength(), 0);
        float strength = 0;
        for (int i = 0; i < 5; i++) {
            long contact = 1240 + i * 80L;
            var first = playback.scene(contact).flights().get(0);
            assertTrue(first.straight());
            assertEquals(i, first.index());
            assertEquals(5, first.total());
            assertEquals(7 - i, first.face().orElseThrow().number());
            var impact = playback.impact(contact);
            assertEquals(0, impact.ageMillis());
            assertTrue(impact.strength() > strength);
            strength = impact.strength();
            assertEquals(i == 4, impact.leaves());
            assertTrue(playback.impact(contact + 30).press() > 0);
        }
        assertEquals(3, playback.scene(1620).piles().number());
        assertEquals(60, playback.impact(1620).ageMillis());
        assertFalse(playback.hasMotion(1620));
        assertEquals(0, playback.impact(1725).strength(), 0);
    }

    @Test
    public void sameNumberComboShowsSameNumberNoticeAndSinglePlayShowsNone() {
        var playback = new TabletopPlayback();
        var before = view(7, 7, 107, 1, RED, 5);
        var afterSingle = view(6, 7, 107, 2, BLUE, 5);
        playback.receive(before, List.of(), 0);
        playback.receive(afterSingle, List.of(new PublicAction(List.of(new Played(20, BLUE, NUMBER, 5)))), 0);
        assertTrue(playback.scene(100).comboNotice().isEmpty());
        assertTrue(playback.scene(350).comboNotice().isEmpty());

        var afterSame = view(3, 7, 107, 5, GREEN, 5);
        var triple = new PublicAction(List.of(
                new Played(20, RED, NUMBER, 5),
                new Played(20, YELLOW, NUMBER, 5),
                new Played(20, GREEN, NUMBER, 5)));
        playback.receive(afterSame, List.of(triple), 500);
        assertEquals(460, playback.sample(500).orElseThrow().durationMillis());

        // 末张绿 5 盖顶。
        var landed = playback.scene(960);
        assertEquals(GREEN, landed.piles().faceColor());
        assertEquals(5, landed.piles().number());
        var notice = landed.comboNotice().orElseThrow();
        assertEquals(ComboKind.SAME_NUMBER, notice.kind());
        assertEquals(5, notice.firstNumber());
        assertEquals(3, notice.count());
        assertEquals(GREEN, notice.finalColor());

        var label = (TranslatableContents) NoticeRenderer.comboLabel(notice).getContents();
        assertEquals("gui.pekora_game_plat.color_cards.combo_same_number", label.getKey());
        assertArrayEquals(new Object[]{5, 3}, label.getArgs());
    }

    @Test
    public void nextActionInterruptsComboNoticeWithoutWaitingAndSameActionPreservesIt() {
        // 情况 A：提示余辉期（t=800）到来下一动作，立即打断组合提示。
        var p1 = new TabletopPlayback();
        var s0 = view(7, 7, 107, 1, RED, 2);
        var s1 = view(2, 7, 107, 6, RED, 7);
        var s2 = view(2, 8, 106, 6, RED, 7);
        var combo = new PublicAction(List.of(
                new Played(20, RED, NUMBER, 3), new Played(20, RED, NUMBER, 4),
                new Played(20, RED, NUMBER, 5), new Played(20, RED, NUMBER, 6),
                new Played(20, RED, NUMBER, 7)));
        p1.receive(s0, List.of(), 0);
        p1.receive(s1, List.of(combo), 0);
        assertTrue(p1.scene(750).comboNotice().isPresent());

        p1.receive(s2, List.of(new PublicAction(List.of(new Drew(10, 1)))), 800);
        var interrupted = p1.scene(800);
        assertEquals(1, interrupted.flights().size());
        assertTrue("下一独立动作开始时应立即打断组合提示", interrupted.comboNotice().isEmpty());

        // 情况 B：组合尚未飞完（t=250）下一动作快速入队，飞牌在 620ms 末张盖顶后立即开播下一动作并打断余辉。
        var p2 = new TabletopPlayback();
        var s3 = view(2, 6, 107, 7, RED, 9);
        p2.receive(s0, List.of(), 0);
        p2.receive(s1, List.of(combo), 0);
        p2.receive(s3, List.of(new PublicAction(List.of(new Played(10, RED, NUMBER, 9)))), 250);
        assertTrue(p2.scene(600).comboNotice().isPresent());
        var at620 = p2.scene(620);
        assertEquals(7, at620.piles().number());
        assertEquals(1, at620.flights().size());
        assertTrue("不应等待 1500ms 才开始下一动作，且提示立即被打断", at620.comboNotice().isEmpty());
        assertEquals(9, p2.scene(920).piles().number());

        // 情况 C：同一次出牌动作附带报单（AnnouncedOne），保留组合提示直至过期。
        var p3 = new TabletopPlayback();
        var s4 = view(1, 7, 107, 4, BLUE, 5);
        var comboWithAnnounce = new PublicAction(List.of(
                new Played(20, BLUE, NUMBER, 7),
                new Played(20, BLUE, NUMBER, 6),
                new Played(20, BLUE, NUMBER, 5),
                new AnnouncedOne(20)));
        p3.receive(view(4, 7, 107, 1, BLUE, 8), List.of(), 0);
        p3.receive(s4, List.of(comboWithAnnounce), 0);
        assertEquals(5, p3.scene(500).piles().number());
        var duringAnnounce = p3.scene(500).comboNotice().orElseThrow();
        assertEquals(7, duringAnnounce.firstNumber());
        assertEquals(5, duringAnnounce.lastNumber());
        assertEquals(3, duringAnnounce.count());

        // 情况 D：连续两次组合，后一次立即替换前一次提示并刷新 1500ms；暂停/中断/纠偏立即清空。
        var s5 = view(1, 5, 107, 6, YELLOW, 5);
        p3.receive(s5, List.of(new PublicAction(List.of(
                new Played(10, RED, NUMBER, 5), new Played(10, YELLOW, NUMBER, 5)))), 1_000);
        var replaced = p3.scene(1_050).comboNotice().orElseThrow();
        assertEquals(ComboKind.SAME_NUMBER, replaced.kind());
        assertEquals(2, replaced.count());
        assertTrue(p3.scene(2_400).comboNotice().isPresent());
        assertTrue(p3.scene(2_500).comboNotice().isEmpty());

        p3.receive(s5, List.of(new PublicAction(List.of(
                new Played(10, RED, NUMBER, 5), new Played(10, YELLOW, NUMBER, 5)))), 3_000);
        assertTrue(p3.scene(3_100).comboNotice().isPresent());
        p3.receive(new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PAUSED, s5.piles(), s5.hands(), s5.turn()),
                List.of(), 3_150);
        assertTrue(p3.scene(3_150).comboNotice().isEmpty());

        // 情况 E：跳帧跳过飞牌但仍在 1500ms 内仍保留提示；若后继动作也已发生则已打断。
        var p4 = new TabletopPlayback();
        p4.receive(s0, List.of(), 0);
        p4.receive(s1, List.of(combo), 0);
        assertTrue(p4.scene(900).comboNotice().isPresent());
        p4.interrupt();
        assertTrue(p4.scene(910).comboNotice().isEmpty());
    }

    @Test
    public void personalHandDepartureFadesOutAllFiveComboCardsSimultaneously() {
        var reorder = new HandReorder();
        var arrival = new HandArrival();
        var departure = new HandDeparture();
        var ctx = new HandReorder.Context(TABLE_ID, ROUND_ID, 20, 480, 270);

        var hand7 = List.of(card("red/3/1"), card("red/4/1"), card("red/5/1"),
                card("red/6/1"), card("red/7/1"), card("blue/1/1"), card("green/9/1"));
        var hand2 = List.of(card("blue/1/1"), card("green/9/1"));

        var f1 = arrival.apply(reorder.sample(ctx, CardHandLayout.compute(480, 270, hand7,
                Map.of("red/3/1", 1, "red/4/1", 2, "red/5/1", 3, "red/6/1", 4, "red/7/1", 5),
                Set.of("red/3/1", "red/4/1", "red/5/1", "red/6/1", "red/7/1"), 0), 1_000L),
                Optional.empty(), 1_000L);
        assertTrue(departure.sample(ctx, f1, 1_000L).isEmpty());

        var f2 = arrival.apply(reorder.sample(ctx, CardHandLayout.compute(480, 270, hand2,
                Map.of(), Set.of(), 0), 1_100L), Optional.empty(), 1_100L);
        var ghosts = departure.sample(ctx, f2, 1_100L);
        assertEquals(5, ghosts.size());
        assertEquals(Set.of("red/3/1", "red/4/1", "red/5/1", "red/6/1", "red/7/1"),
                ghosts.stream().map(g -> g.card().id()).collect(java.util.stream.Collectors.toSet()));
        assertTrue(reorder.isAnimating(1_100L));
        assertTrue(departure.sample(ctx, f2, 1_100L + HandDeparture.DURATION_MS).isEmpty());
    }

    private static Card card(String id) {
        return StandardDeck.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }

    private static ColorCardsTabletop view(int countA, int countB, int stock, int discard,
                                           CardColor color, int number) {
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(stock, discard, NUMBER, number, color, false),
                List.of(new Hand(20, 0, Optional.of(PLAYER_A), countA),
                        new Hand(10, 2, Optional.of(PLAYER_B), countB)),
                Optional.of(new PublicTurn(20, false, true, 0, Optional.empty())));
    }
}
