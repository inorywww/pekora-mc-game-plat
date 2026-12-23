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

        // 玩家按 Esc 收起界面后再右键重开（重建 ColorCardsScreen），同手牌绝不误亮。
        ClientColorCards.collapse();
        ClientColorCards.replace(Optional.of(snap1), Panel.OPEN, 1_500L);
        assertFalse(ClientColorCards.handArrival().hasActiveHighlights(1_500L));

        // 摸入一张新牌后短时收起并重开：窗口内自然延续，过 600ms 后自动熄灭。
        var hand2 = List.of(card("red/5/1"), card("yellow/2/1"), card("blue/8/1"), card("green/4/1"));
        var snap2 = snapshot(ROUND_ID, 0, hand2, true);
        ClientColorCards.replace(Optional.of(snap2), Panel.KEEP, 2_000L);
        ClientColorCards.collapse();
        ClientColorCards.replace(Optional.of(snap2), Panel.OPEN, 2_250L);
        assertEquals(1.0f, ClientColorCards.handArrival().highlightOf("green/4/1", 2_250L), 1e-4f);
        assertEquals(0.0f, ClientColorCards.handArrival().highlightOf("green/4/1", 2_600L), 1e-4f);

        // 界面收起期间收到罚摸，超过 600ms 后再打开界面，不再残留过期高亮。
        ClientColorCards.collapse();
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
