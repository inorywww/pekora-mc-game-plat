package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltyAccepted;
import dev.gameplat.engine.games.colorcards.event.CardEffect.Skipped;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

public class HandArrivalTest {
    private static final ResourceLocation DIM = ResourceLocation.tryParse("minecraft:overworld");
    private static final UUID TABLE_ID = new UUID(52, 17);
    private static final UUID ROUND_ID = new UUID(52, 170);
    private static final UUID PLAYER_A = new UUID(0, 1);
    private static final UUID PLAYER_B = new UUID(0, 2);

    @After
    public void resetClientState() {
        ClientColorCards.replace(Optional.empty(), Panel.CLOSE, 0L);
    }

    @Test
    public void activeDecisionMakesPenaltyCardsOnBothPagesImmediatelyClickable() {
        var sorted = CardHandLayout.sortByColor(StandardDeck.cards());
        int last = HandArea.capacity(320) + 1;
        var hand = sorted.subList(0, last + 1);
        var arrival = new HandArrival();
        arrival.sync(snapshot(ROUND_ID, 0, sorted.subList(1, last), false), 0);
        arrival.sync(snapshot(ROUND_ID, 0, hand, true), 100);
        for (int i = 0; i <= 1; i++) {
            var added = hand.get(i == 0 ? 0 : last);
            var target = CardHandLayout.compute(320, 240, hand, Map.of(), Set.of(added.id()), i);
            var frame = arrival.apply(target, Optional.empty(), 100);
            var slot = frame.layout().slots().stream().filter(s -> s.card().equals(added)).findFirst().orElseThrow();
            assertTrue(slot.interactive());
            assertEquals(1f, frame.visuals().get(slot.index()).highlight(), 0);
            assertEquals(slot, frame.clickTarget(slot.x() + 1, slot.y() + 2).orElseThrow());
        }
        arrival.sync(null, 110);
        arrival.sync(snapshot(ROUND_ID, 0, hand, true), 120);
        assertFalse(arrival.hasActiveHighlights(120));
    }

    @Test
    public void openingDealFadesInNearSeatAndRecoversOnPauseInterruptOrLateJoin() {
        var hands = List.of(
                new Hand(0, 0, Optional.of(PLAYER_A), 7),
                new Hand(1, 1, Optional.of(PLAYER_B), 7),
                new Hand(2, 2, Optional.of(new UUID(0, 3)), 7),
                new Hand(3, 3, Optional.of(new UUID(0, 4)), 7));
        var view = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(93, 1, CardKind.NUMBER, 5, CardColor.RED, false),
                hands, Optional.of(new PublicTurn(0, true, true, 0, Optional.empty())));

        var playback = new TabletopPlayback();
        long start = 10_000L;
        playback.receive(view, List.of(), start, true);

        // 先手席位 0 的第 1 张牌在 t=0 起飞、飞行 250ms；60%（150ms）前不可见，80%（200ms）过半淡入，250ms 完整显示。
        float[] at150 = playback.openingDealAlphas(TABLE_ID, ROUND_ID, 0, start + 150L).orElseThrow();
        assertEquals(7, at150.length);
        assertEquals(0.0f, at150[0], 1e-4f);
        assertEquals(0.0f, at150[1], 1e-4f);

        float[] at200 = playback.openingDealAlphas(TABLE_ID, ROUND_ID, 0, start + 200L).orElseThrow();
        assertEquals(0.5f, at200[0], 1e-4f);
        assertEquals(0.0f, at200[1], 1e-4f);

        float[] at250 = playback.openingDealAlphas(TABLE_ID, ROUND_ID, 0, start + 250L).orElseThrow();
        assertEquals(1.0f, at250[0], 1e-4f);
        assertEquals(0.0f, at250[1], 1e-4f);

        // 顺时针下一席（席位 1）晚 50ms 起飞，在 t=250ms 正好过半淡入，t=300ms 完整落座。
        float[] seat1At250 = playback.openingDealAlphas(TABLE_ID, ROUND_ID, 1, start + 250L).orElseThrow();
        assertEquals(0.5f, seat1At250[0], 1e-4f);
        float[] seat1At300 = playback.openingDealAlphas(TABLE_ID, ROUND_ID, 1, start + 300L).orElseThrow();
        assertEquals(1.0f, seat1At300[0], 1e-4f);

        // HandArrival 合并发牌淡入透明度时，开局初手不触发新摸高亮。
        var initialHand = StandardDeck.cards().subList(0, 7);
        var arrival = new HandArrival();
        arrival.sync(snapshot(ROUND_ID, 0, initialHand, false), start);
        assertFalse(arrival.hasActiveHighlights(start));
        var layout = CardHandLayout.compute(480, 270, initialHand, Map.of(), Set.of(), 0);
        var frame = arrival.apply(layout, Optional.of(at200), start + 200L);
        assertEquals(0.5f, frame.visuals().get(0).alpha(), 1e-4f);
        assertEquals(0.0f, frame.visuals().get(1).alpha(), 1e-4f);
        assertEquals(0.0f, frame.visuals().get(0).highlight(), 1e-4f);

        // 发牌及翻起始牌结束后（四人局 1900ms）返回空，全部牌全不透明。
        assertTrue(playback.openingDealAlphas(TABLE_ID, ROUND_ID, 0, start + 1_900L).isEmpty());

        // 暂停、中断与中途加入（newDeal=false）都不隐藏手牌。
        var pausedPlayback = new TabletopPlayback();
        pausedPlayback.receive(view, List.of(), start, true);
        assertTrue(pausedPlayback.openingDealAlphas(TABLE_ID, ROUND_ID, 0, start + 200L).isPresent());
        pausedPlayback.receive(new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PAUSED,
                view.piles(), hands, view.turn()), List.of(), start + 220L, false);
        assertTrue(pausedPlayback.openingDealAlphas(TABLE_ID, ROUND_ID, 0, start + 230L).isEmpty());

        var interrupted = new TabletopPlayback();
        interrupted.receive(view, List.of(), start, true);
        interrupted.interrupt();
        assertTrue(interrupted.openingDealAlphas(TABLE_ID, ROUND_ID, 0, start + 200L).isEmpty());

        var lateJoin = new TabletopPlayback();
        lateJoin.receive(view, List.of(), start, false);
        assertTrue(lateJoin.openingDealAlphas(TABLE_ID, ROUND_ID, 0, start + 100L).isEmpty());
    }

    @Test
    public void newlyDrawnDuplicateFaceHighlightsOnlyNewCopyInColorOrderFor600ms() {
        assertEquals(600L, HandArrival.HIGHLIGHT_MS);
        var arrival = new HandArrival();
        var baseHand = List.of(card("red/5/1"), card("blue/3/1"), card("green/9/1"));
        arrival.sync(snapshot(ROUND_ID, 0, baseHand, true), 1_000L);
        assertFalse(arrival.hasActiveHighlights(1_000L));

        // 摸入与红 5/1 同牌面的第二张副本 red/5/2，仅新副本高亮，原副本不高亮。
        var afterDraw = List.of(card("red/5/1"), card("blue/3/1"), card("green/9/1"), card("red/5/2"));
        arrival.sync(snapshot(ROUND_ID, 0, afterDraw, true), 2_000L);

        var target = CardHandLayout.compute(480, 270, afterDraw, Map.of(), Set.of("red/5/1", "red/5/2"), 0);
        // 按颜色稳定排序：red/5/1 在 0 号位，新摸的 red/5/2 插入在 1 号位。
        assertEquals("red/5/1", target.slots().get(0).card().id());
        assertEquals("red/5/2", target.slots().get(1).card().id());

        var atStart = arrival.apply(target, Optional.empty(), 2_000L);
        assertEquals(0.0f, atStart.visuals().get(0).highlight(), 1e-4f);
        assertEquals(0, atStart.visuals().get(0).liftY());
        assertEquals(1.0f, atStart.visuals().get(1).highlight(), 1e-4f);
        assertEquals(HandArrival.NEW_CARD_LIFT, atStart.visuals().get(1).liftY());
        assertEquals(target.baseY() - HandArrival.NEW_CARD_LIFT, atStart.layout().slots().get(1).y());

        // 抬高后的顶部露出区域可通过返回布局直接命中。
        var liftedSlot = atStart.layout().slots().get(1);
        assertTrue(atStart.clickTarget(liftedSlot.x() + 6, liftedSlot.y() + liftedSlot.height()).isEmpty());
        assertEquals("red/5/2",
                atStart.clickTarget(liftedSlot.x() + 6, liftedSlot.y() + 2).orElseThrow().card().id());

        // 前 350ms 保持满亮，后 250ms 平滑淡出至 600ms 结束。
        var middle = arrival.apply(target, Optional.empty(), 2_300L);
        assertEquals(0f, middle.visuals().get(0).sweep(), 0);
        assertEquals(.5f, middle.visuals().get(1).sweep(), 0);
        assertEquals(1.0f, arrival.highlightOf("red/5/2", 2_350L), 1e-4f);
        assertEquals(0.5f, arrival.highlightOf("red/5/2", 2_475L), 1e-4f);
        var atEnd = arrival.apply(target, Optional.empty(), 2_600L);
        assertEquals(0.0f, atEnd.visuals().get(1).highlight(), 1e-4f);
        assertEquals(0, atEnd.visuals().get(1).liftY());
        assertEquals(target.baseY(), atEnd.layout().slots().get(1).y());
        assertFalse(arrival.hasActiveHighlights(2_600L));

        // 若新摸牌在 0.6 秒内已被玩家选中，不叠加额外的 NEW_CARD_LIFT，避免超过选中高度。
        var selectedTarget = CardHandLayout.compute(480, 270, afterDraw, Map.of("red/5/2", 1), Set.of("red/5/2"), 0);
        arrival.sync(snapshot(ROUND_ID, 0, List.of(card("red/5/1"), card("blue/3/1"), card("green/9/1")), true), 3_000L);
        arrival.sync(snapshot(ROUND_ID, 0, afterDraw, true), 3_100L);
        var selectedFrame = arrival.apply(selectedTarget, Optional.empty(), 3_200L);
        assertEquals(0, selectedFrame.visuals().get(1).liftY());
        assertEquals(selectedTarget.baseY() - CardHandLayout.SELECTED_LIFT, selectedFrame.layout().slots().get(1).y());
    }

    @Test
    public void singleDrawPopsBetweenColorsAndNudgesNeighborsWithoutTakingOverTheirClicks() {
        var arrival = new HandArrival();
        var hand = List.of(card("red/5/1"), card("blue/3/1"), card("green/9/1"), card("yellow/7/1"));
        arrival.sync(snapshot(ROUND_ID, 0, hand.subList(0, 3), false), 0);
        arrival.sync(snapshot(ROUND_ID, 0, hand, false), 100);
        var layout = CardHandLayout.compute(480, 270, hand, Map.of(), Set.of(), 0);
        var frame = arrival.apply(layout, Optional.empty(), 180);
        var slots = frame.layout().slots();
        assertEquals(hand.get(3), slots.get(1).card());
        assertTrue(frame.visuals().get(1).liftY() > HandArrival.NEW_CARD_LIFT);
        assertTrue(slots.get(0).x() < layout.slots().get(0).x());
        assertTrue(slots.get(2).x() > layout.slots().get(2).x());
        assertEquals(layout.slots().get(3), slots.get(3));
        for (var slot : slots) assertEquals(slot, frame.clickTarget(slot.x(), slot.y()).orElseThrow());
        var rebound = arrival.apply(layout, Optional.empty(), 340).layout().slots();
        assertTrue(rebound.get(0).x() > layout.slots().get(0).x());
        assertTrue(rebound.get(2).x() < layout.slots().get(2).x());
        assertEquals(layout, arrival.apply(layout, Optional.empty(), 700).layout());
        assertFalse(arrival.takeSettle(700));
    }

    @Test
    public void earlyReplyResolvesAgainstPublicLandingsEvenWhenRenderPrecedesTheNextPrivateUpdate() {
        var arrival = new HandArrival();
        var playback = new TabletopPlayback();
        var hand = StandardDeck.cards().subList(0, 9);
        playback.receive(viewWithCount(7), List.of(), 0);
        arrival.sync(snapshot(ROUND_ID, 0, hand.subList(0, 7), false), 0, playback.landings(), false);
        var after = snapshot(ROUND_ID, 0, hand, false);
        arrival.sync(after, 100, playback.landings(), true);
        arrival.sync(after, 110, playback.landings(), false);
        assertEquals(7, arrival.visibleHand(hand, playback.landings(), 110).size());
        playback.receive(viewWithCount(9), List.of(new PublicAction(
                List.of(new PenaltyAccepted(0, 2), new Drew(0, 2)))), 120);
        var times = playback.landings().forSeat(0, 9, 2);
        assertEquals(2, times.size());
        assertEquals(7, arrival.visibleHand(hand, playback.landings(), 251).size());
        assertEquals(8, arrival.visibleHand(hand, playback.landings(), times.get(0)).size());
        arrival.sync(after, times.get(0) + 1, playback.landings(), false);
        assertEquals(hand, arrival.visibleHand(hand, playback.landings(), times.get(1)));
        long at = times.get(1) + HandArrival.HIGHLIGHT_MS;
        assertFalse(arrival.takeSettle(at - 1));
        assertTrue(arrival.takeSettle(at));
        assertFalse(arrival.takeSettle(at + 1));
    }

    @Test
    public void oneCornerFollowsTheOriginalCardThroughAnEarlyReceiptAndOnlyTheFirstLanding() {
        var arrival = new HandArrival();
        var playback = new TabletopPlayback();
        var hand = List.of(card("green/9/1"), card("red/5/1"), card("blue/3/1"));
        String original = hand.get(0).id();
        playback.receive(viewWithCount(1), List.of(), 0);
        arrival.sync(snapshot(ROUND_ID, 0, hand.subList(0, 1), false), 0, playback.landings(), false);
        var after = snapshot(ROUND_ID, 0, hand, false);
        arrival.sync(after, 100, playback.landings(), true);
        playback.receive(viewWithCount(3), List.of(new PublicAction(
                List.of(new PenaltyAccepted(0, 2), new Drew(0, 2)))), 120);
        var times = playback.landings().forSeat(0, 3);
        long first = times.get(0), second = times.get(1);
        assertEquals(1, arrival.visibleHand(hand, playback.landings(), first - 1).size());
        assertEquals(-1, arrival.unfoldAge(original, first - 1));
        assertEquals(2, arrival.visibleHand(hand, playback.landings(), first).size());
        assertEquals(0, arrival.unfoldAge(original, first));
        assertEquals(-1, arrival.unfoldAge(hand.get(1).id(), first));
        arrival.sync(after, first + 1, playback.landings(), false);
        assertEquals(second - first, arrival.unfoldAge(original, second));
        assertEquals(second - first, playback.landings().unfoldAge(0, second));
        assertEquals(-1, arrival.unfoldAge(hand.get(2).id(), second));
        arrival.reset();
        arrival.sync(after, second + 1);
        assertEquals(-1, arrival.unfoldAge(original, second + 1));
    }

    @Test
    public void confirmingSkipDoesNotRevealLightningCardsBeforeTheyLand() {
        var arrival = new HandArrival();
        var playback = new TabletopPlayback();
        var cards = StandardDeck.cards().subList(0, 9);
        playback.receive(viewWithCount(7), List.of(), 0);
        arrival.sync(snapshot(ROUND_ID, 0, cards.subList(0, 7), false), 0, playback.landings(), false);
        var next = viewWithCount(9);
        var skip = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING, next.piles(), next.hands(),
                Optional.of(new PublicTurn(0, false, true, 0, Optional.empty(), 2000)));
        var decision = new Decision(new Token(ROUND_ID, 2, 0), Set.of(Action.CONFIRM_SKIP),
                List.of(), false, List.of());
        var after = snapshot(ROUND_ID, 0, cards, false);
        var view = new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, ROUND_ID, after.seats(), after.table(),
                Optional.of(new Personal(0, cards, Optional.of(decision))), Optional.empty(), 0, Optional.empty());
        playback.receive(skip, List.of(new PublicAction(List.of(new LightningEffect.Accepted(0, 2),
                new Drew(0, 2), new Skipped(1, 0)))), 100);
        arrival.sync(view, 100, playback.landings(), false);
        var times = playback.landings().forSeat(0, 9, 2);
        assertEquals(2, times.size());
        assertEquals(7, arrival.visibleHand(cards, playback.landings(), 100).size());
        playback.receive(next, List.of(), 130);
        arrival.sync(after, 130, playback.landings(), false);
        assertTrue(playback.hasMotion(130));
        assertEquals(7, arrival.visibleHand(cards, playback.landings(), times.get(0) - 1).size());
        assertEquals(8, arrival.visibleHand(cards, playback.landings(), times.get(0)).size());
        assertEquals(cards, arrival.visibleHand(cards, playback.landings(), times.get(1)));
    }

    private static ColorCardsTabletop viewWithCount(int count) {
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(114 - count, 1, CardKind.NUMBER, 7, CardColor.RED, false),
                List.of(new Hand(0, 0, Optional.of(PLAYER_A), count), new Hand(1, 2, Optional.of(PLAYER_B), 7)),
                Optional.of(new PublicTurn(1, false, true, 0, Optional.empty(), 0)));
    }

    @Test
    public void lateJoinDuringRecycleKeepsTheImmediateOrdinaryCardAndOnlyWaitsForPendingCopies() {
        var arrival = new HandArrival();
        var playback = new TabletopPlayback();
        var hand = StandardDeck.cards().subList(0, 12);
        playback.receive(viewWithCount(7), List.of(), 0);
        playback.receive(viewWithCount(12), List.of(new PublicAction(List.of(new PenaltyAccepted(0, 4),
                new Drew(0, 1), new PublicAction.Recycled(10), new Drew(0, 3), new Drew(0, 1)))), 0);
        var times = playback.landings().forSeat(0, 12);
        arrival.sync(snapshot(ROUND_ID, 0, hand, false), times.get(0), playback.landings(), false);
        var visible = arrival.visibleHand(hand, playback.landings(), times.get(0));
        assertEquals(9, visible.size());
        assertEquals(hand.subList(0, 8), visible.subList(0, 8));
        assertEquals(hand.get(11), visible.get(8));
        assertEquals(hand, arrival.visibleHand(hand, playback.landings(), times.get(3)));
        assertFalse(arrival.takeSettle(times.get(3) + HandArrival.HIGHLIGHT_MS));
    }

    @Test
    public void interruptedWorldQueueCancelsSettleWhileHandIsHidden() {
        var arrival = new HandArrival();
        var playback = new TabletopPlayback();
        var hand = StandardDeck.cards().subList(0, 9);
        playback.receive(viewWithCount(7), List.of(), 0);
        arrival.sync(snapshot(ROUND_ID, 0, hand.subList(0, 7), false), 0, playback.landings(), false);
        playback.receive(viewWithCount(9), List.of(new PublicAction(
                List.of(new PenaltyAccepted(0, 2), new Drew(0, 2)))), 120);
        arrival.sync(snapshot(ROUND_ID, 0, hand, false), 120, playback.landings(), false);
        long at = playback.landings().forSeat(0, 9).get(1) + HandArrival.HIGHLIGHT_MS;
        playback.interrupt();
        assertFalse(arrival.takeSettle(at));
        assertEquals(hand, arrival.visibleHand(hand, playback.landings(), at));
    }

    @Test
    public void oneSettleAtEndOfFreshBatchAndNoneOnJoinLagOrSeatChange() {
        var arrival = new HandArrival();
        var first = List.of(card("red/5/1"));
        var batch = List.of(card("red/5/1"), card("green/9/1"), card("yellow/7/1"));
        arrival.sync(snapshot(ROUND_ID, 0, batch, false), 1000);
        assertFalse(arrival.takeSettle(1600));
        for (long now : List.of(2000L, 3000L, 4000L)) {
            arrival.sync(snapshot(ROUND_ID, 0, first, false), now - 1);
            arrival.sync(snapshot(ROUND_ID, 0, batch, false), now);
            assertFalse(arrival.takeSettle(now + 599));
            if (now == 4000) arrival.sync(snapshot(ROUND_ID, 1, batch, false), now + 600);
            assertEquals(now == 2000, arrival.takeSettle(now == 3000 ? now + 900 : now + 600));
            assertFalse(arrival.takeSettle(now + 650));
        }
    }

    @Test
    public void multipleDrawsImmediatePlayAndReshuffleReacquireTrackIndependently() {
        var arrival = new HandArrival();
        var initial = List.of(card("red/5/1"), card("green/9/1"));
        arrival.sync(snapshot(ROUND_ID, 0, initial, false), 1_000L);

        // 一次罚摸收到 4 张牌，全部独立高亮 600ms，旧牌保持不动。
        var afterPenalty = List.of(
                card("red/5/1"), card("green/9/1"),
                card("red/2/1"), card("yellow/7/1"), card("blue/skip/1"), card("none/wild/1"));
        arrival.sync(snapshot(ROUND_ID, 0, afterPenalty, false), 2_000L);
        assertEquals(0.0f, arrival.highlightOf("red/5/1", 2_000L), 1e-4f);
        assertEquals(0.0f, arrival.highlightOf("green/9/1", 2_000L), 1e-4f);
        assertEquals(1.0f, arrival.highlightOf("red/2/1", 2_000L), 1e-4f);
        assertEquals(1.0f, arrival.highlightOf("yellow/7/1", 2_000L), 1e-4f);
        assertEquals(1.0f, arrival.highlightOf("blue/skip/1", 2_000L), 1e-4f);
        assertEquals(1.0f, arrival.highlightOf("none/wild/1", 2_000L), 1e-4f);

        // 300ms 后再摸入同牌面副本 yellow/7/2：前一批于 2600ms 结束，新一张延续至 2900ms。
        var afterSecondDraw = List.of(
                card("red/5/1"), card("green/9/1"),
                card("red/2/1"), card("yellow/7/1"), card("blue/skip/1"), card("none/wild/1"),
                card("yellow/7/2"));
        arrival.sync(snapshot(ROUND_ID, 0, afterSecondDraw, true), 2_300L);
        assertEquals(0.0f, arrival.highlightOf("yellow/7/1", 2_600L), 1e-4f);
        assertEquals(1.0f, arrival.highlightOf("yellow/7/2", 2_600L), 1e-4f);

        // 窗口内立刻打出 yellow/7/2，其高亮立即清除；后续洗牌再摸回同一 ID 时重新高亮。
        arrival.sync(snapshot(ROUND_ID, 0, afterPenalty, true), 2_650L);
        assertEquals(0.0f, arrival.highlightOf("yellow/7/2", 2_650L), 1e-4f);

        arrival.sync(snapshot(ROUND_ID, 0, afterSecondDraw, true), 5_000L);
        assertEquals(1.0f, arrival.highlightOf("yellow/7/2", 5_000L), 1e-4f);
        assertEquals(0.0f, arrival.highlightOf("yellow/7/1", 5_000L), 1e-4f);
    }

    @Test
    public void closingAndReopeningScreenOrSwitchingContextNeverFalselyHighlights() {
        var hand1 = List.of(card("red/5/1"), card("yellow/2/1"), card("blue/8/1"));
        var snap1 = snapshot(ROUND_ID, 0, hand1, true);
        ClientColorCards.replace(Optional.of(snap1), Panel.OPEN, 1_000L);
        assertFalse(ClientColorCards.handArrival().hasActiveHighlights(1_000L));

        // 从原版菜单返回操作界面，同手牌绝不误亮。
        ClientColorCards.replace(Optional.of(snap1), Panel.OPEN, 1_500L);
        assertFalse(ClientColorCards.handArrival().hasActiveHighlights(1_500L));

        // 摸入一张新牌后短时切换前台，窗口内自然延续，过 600ms 后自动熄灭。
        var hand2 = List.of(card("red/5/1"), card("yellow/2/1"), card("blue/8/1"), card("green/4/1"));
        var snap2 = snapshot(ROUND_ID, 0, hand2, true);
        ClientColorCards.replace(Optional.of(snap2), Panel.KEEP, 2_000L);
        ClientColorCards.replace(Optional.of(snap2), Panel.OPEN, 2_250L);
        assertEquals(1.0f, ClientColorCards.handArrival().highlightOf("green/4/1", 2_250L), 1e-4f);
        assertEquals(0.0f, ClientColorCards.handArrival().highlightOf("green/4/1", 2_600L), 1e-4f);

        // 前台遮挡期间收到罚摸，超过 600ms 后再打开界面，不再残留过期高亮。
        var hand3 = List.of(card("red/5/1"), card("yellow/2/1"), card("blue/8/1"), card("green/4/1"), card("red/9/1"));
        var snap3 = snapshot(ROUND_ID, 0, hand3, false);
        ClientColorCards.replace(Optional.of(snap3), Panel.KEEP, 3_000L);
        ClientColorCards.replace(Optional.of(snap3), Panel.OPEN, 4_000L);
        assertFalse(ClientColorCards.handArrival().hasActiveHighlights(4_000L));

        // 切新局、接替他席或断线重连后建立新基线，所有手牌都不误亮。
        var nextRound = snapshot(new UUID(52, 999), 0, hand3, false);
        ClientColorCards.replace(Optional.of(nextRound), Panel.OPEN, 4_500L);
        assertFalse(ClientColorCards.handArrival().hasActiveHighlights(4_500L));

        var takenOverSeat = snapshot(new UUID(52, 999), 1, hand2, true);
        ClientColorCards.replace(Optional.of(takenOverSeat), Panel.OPEN, 4_800L);
        assertFalse(ClientColorCards.handArrival().hasActiveHighlights(4_800L));

        ClientColorCards.replace(Optional.empty(), Panel.CLOSE, 5_000L);
        ClientColorCards.replace(Optional.of(snap3), Panel.OPEN, 5_200L);
        assertFalse(ClientColorCards.handArrival().hasActiveHighlights(5_200L));
    }

    private static Card card(String id) {
        return StandardDeck.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }

    private static ColorCardsSnapshot snapshot(UUID roundId, int seat, List<Card> hand, boolean withDecision) {
        var top = card("red/3/1");
        var table = new Table(top, new TableColors(CardColor.RED, CardColor.RED),
                80, seat, true, 0, 0, false, 30_000L, false,
                new PublicTimer(1, 30_000L));
        Optional<Decision> decision = withDecision
                ? Optional.of(new Decision(new Token(roundId, 1L, seat),
                Set.of(Action.PLAY, Action.DRAW), hand, true, List.of()))
                : Optional.empty();
        var personal = new Personal(seat, hand, decision);
        var seats = List.of(
                new SeatEntry(0, PLAYER_A, "PlayerA", seat == 0 ? hand.size() : 7),
                new SeatEntry(1, PLAYER_B, "PlayerB", seat == 1 ? hand.size() : 7));
        return new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, roundId, seats,
                Optional.of(table), Optional.of(personal), Optional.empty(), 0L, Optional.empty());
    }
}
