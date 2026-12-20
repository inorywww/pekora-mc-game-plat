package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

public class HandReorderTest {
    private static final ResourceLocation DIM = ResourceLocation.tryParse("minecraft:overworld");
    private static final UUID TABLE_ID = new UUID(52, 16);
    private static final UUID ROUND_ID = new UUID(52, 17);
    private static final UUID PLAYER = new UUID(0, 1);

    @Test
    public void interpolatesByCardIdAndDistinguishesDuplicateFaces() {
        assertTrue(HandReorder.DURATION_MS >= 150L && HandReorder.DURATION_MS <= 200L);

        var reorder = new HandReorder();
        var ctx = new HandReorder.Context(TABLE_ID, ROUND_ID, 0, 480, 270);
        var initialHand = List.of(card("red/5/1"), card("red/5/2"), card("blue/5/1"), card("green/9/1"));
        var target1 = CardHandLayout.compute(480, 270, initialHand, Map.of(), Set.of(), 0);
        var displayed1 = reorder.sample(ctx, target1, 1_000L);
        assertFalse(reorder.isAnimating(1_000L));
        int oldRed5Copy2X = slotOf(displayed1, "red/5/2").x();
        int oldGreen9X = slotOf(displayed1, "green/9/1").x();

        // 移除同牌面的第一张副本 red/5/1，其余三张（含 red/5/2）平滑左移重排。
        var reducedHand = List.of(card("red/5/2"), card("blue/5/1"), card("green/9/1"));
        var target2 = CardHandLayout.compute(480, 270, reducedHand, Map.of(), Set.of(), 0);
        int newRed5Copy2X = slotOf(target2, "red/5/2").x();
        int newGreen9X = slotOf(target2, "green/9/1").x();
        assertNotEquals(oldRed5Copy2X, newRed5Copy2X);

        var atStart = reorder.sample(ctx, target2, 1_000L);
        assertTrue(reorder.isAnimating(1_000L));
        assertEquals(oldRed5Copy2X, slotOf(atStart, "red/5/2").x());
        assertEquals(oldGreen9X, slotOf(atStart, "green/9/1").x());

        // 中点 smoothstep(0.5) = 0.5，画面位置正好处于起点与目标正中。
        var atMid = reorder.sample(ctx, target2, 1_000L + HandReorder.DURATION_MS / 2);
        assertTrue(reorder.isAnimating(1_000L + HandReorder.DURATION_MS / 2));
        assertEquals(Math.round((oldRed5Copy2X + newRed5Copy2X) / 2.0), slotOf(atMid, "red/5/2").x());
        assertEquals(Math.round((oldGreen9X + newGreen9X) / 2.0), slotOf(atMid, "green/9/1").x());

        // 到达时长及超时后精准收敛到目标槽位。
        var atEnd = reorder.sample(ctx, target2, 1_000L + HandReorder.DURATION_MS);
        assertFalse(reorder.isAnimating(1_000L + HandReorder.DURATION_MS));
        assertEquals(newRed5Copy2X, slotOf(atEnd, "red/5/2").x());
        assertEquals(newGreen9X, slotOf(atEnd, "green/9/1").x());

        var afterEnd = reorder.sample(ctx, target2, 2_000L);
        assertEquals(newRed5Copy2X, slotOf(afterEnd, "red/5/2").x());

        // 新增牌 yellow/3/1 直接落位，原有牌为腾出空间平滑滑行。
        var expandedHand = List.of(card("red/5/2"), card("yellow/3/1"), card("blue/5/1"), card("green/9/1"));
        var target3 = CardHandLayout.compute(480, 270, expandedHand, Map.of(), Set.of(), 0);
        var onAdd = reorder.sample(ctx, target3, 2_000L);
        assertTrue(reorder.isAnimating(2_000L));
        assertEquals(slotOf(target3, "yellow/3/1").x(), slotOf(onAdd, "yellow/3/1").x());
        assertEquals(newRed5Copy2X, slotOf(onAdd, "red/5/2").x());
    }

    @Test
    public void hitTestsAtDisplayedPositionDuringMotionAndPreservesSelection() {
        var reorder = new HandReorder();
        var selection = new HandSelection();
        var ctx = new HandReorder.Context(TABLE_ID, ROUND_ID, 0, 560, 270);

        // 先放 8 张牌，再移除右侧 4 张，让左侧留存牌整体向右大跨度平移（80px > 单牌宽 36px）。
        var initialHand = List.of(
                card("red/5/1"), card("red/6/1"), card("red/7/1"), card("red/8/1"),
                card("green/1/1"), card("green/2/1"), card("green/3/1"), card("green/4/1"));
        var snap1 = snapshot(1L, card("red/2/1"), initialHand,
                List.of(card("red/5/1"), card("red/6/1"), card("red/7/1"), card("red/8/1")), true);
        var p1 = selection.evaluate(snap1);
        var layout1 = CardHandLayout.compute(560, 270, initialHand, p1.orderMap(), p1.interactiveIds(), 0);
        var startDisplayed = reorder.sample(ctx, layout1, 1_000L);
        int oldRed5X = slotOf(startDisplayed, "red/5/1").x();

        var afterPlayHand = List.of(card("red/5/1"), card("red/6/1"), card("red/7/1"), card("red/8/1"));
        var snap2 = snapshot(1L, card("red/2/1"), afterPlayHand, afterPlayHand, true);
        var p2 = selection.evaluate(snap2);
        var target2 = CardHandLayout.compute(560, 270, afterPlayHand, p2.orderMap(), p2.interactiveIds(), 0);
        int targetRed5X = slotOf(target2, "red/5/1").x();
        assertTrue("位移应大于单牌宽度，便于区分起点、当前点与目标点", targetRed5X - oldRed5X > CardHandLayout.CARD_WIDTH);

        reorder.sample(ctx, target2, 1_000L);

        // 移动中点：点击当前画面位置命中 red/5/1；点击已腾空的原起点和未到达的终点均不误命中 red/5/1。
        long midTime = 1_000L + HandReorder.DURATION_MS / 2;
        var midDisplayed = reorder.sample(ctx, target2, midTime);
        var midRed5 = slotOf(midDisplayed, "red/5/1");
        int midY = midRed5.y() + 20;

        assertEquals("red/5/1", midDisplayed.hitTest(midRed5.x() + 10, midY).orElseThrow().card().id());
        assertTrue("原起点已腾空，不得命中", midDisplayed.hitTest(oldRed5X + 10, midY).isEmpty());
        assertNotEquals("未到达的目标位不应命中 red/5/1", Optional.of("red/5/1"),
                midDisplayed.hitTest(targetRed5X + 10, midY).map(s -> s.card().id()));

        // 在移动中点选 red/5/1，再在 20ms 后点选仍在移动的 red/6/1，顺序与选择保留且无跳变。
        assertTrue(selection.toggle(snap2, midDisplayed.hitTest(midRed5.x() + 10, midY).orElseThrow().card()));
        var pSelected1 = selection.evaluate(snap2);
        var targetSelected1 = CardHandLayout.compute(560, 270, afterPlayHand,
                pSelected1.orderMap(), pSelected1.interactiveIds(), 0);
        var retargeted1 = reorder.sample(ctx, targetSelected1, midTime);
        assertEquals(midRed5.x(), slotOf(retargeted1, "red/5/1").x());
        assertEquals(midRed5.y(), slotOf(retargeted1, "red/5/1").y());
        assertTrue(slotOf(retargeted1, "red/5/1").selected());
        assertEquals(1, slotOf(retargeted1, "red/5/1").orderNumber());

        long clickSecondTime = midTime + 20L;
        var atSecondClick = reorder.sample(ctx, targetSelected1, clickSecondTime);
        var movingRed6 = slotOf(atSecondClick, "red/6/1");
        assertTrue(selection.toggle(snap2, atSecondClick.hitTest(movingRed6.x() + 10, movingRed6.y() + 20)
                .orElseThrow().card()));
        var pSelected2 = selection.evaluate(snap2);
        var targetSelected2 = CardHandLayout.compute(560, 270, afterPlayHand,
                pSelected2.orderMap(), pSelected2.interactiveIds(), 0);
        reorder.sample(ctx, targetSelected2, clickSecondTime);

        var settled = reorder.sample(ctx, targetSelected2, clickSecondTime + HandReorder.DURATION_MS);
        assertFalse(reorder.isAnimating(clickSecondTime + HandReorder.DURATION_MS));
        assertEquals(List.of("red/5/1", "red/6/1"), selection.selectedIds());
        assertEquals(1, slotOf(settled, "red/5/1").orderNumber());
        assertEquals(2, slotOf(settled, "red/6/1").orderNumber());
        assertEquals(settled.baseY() - CardHandLayout.SELECTED_LIFT, slotOf(settled, "red/5/1").y());
        assertEquals(settled.baseY() - CardHandLayout.SELECTED_LIFT, slotOf(settled, "red/6/1").y());
    }

    @Test
    public void clearsStaleSelectionDuringMotionOnCardRemovalAndDecisionChange() {
        var reorder = new HandReorder();
        var selection = new HandSelection();
        var ctx = new HandReorder.Context(TABLE_ID, ROUND_ID, 0, 480, 270);

        var hand1 = List.of(card("red/5/1"), card("red/6/1"), card("red/7/1"), card("blue/9/1"));
        var snap1 = snapshot(1L, card("red/2/1"), hand1,
                List.of(card("red/5/1"), card("red/6/1"), card("red/7/1")), true);
        assertTrue(selection.toggle(snap1, card("red/5/1")));
        assertTrue(selection.toggle(snap1, card("red/6/1")));

        var p1 = selection.evaluate(snap1);
        reorder.sample(ctx, CardHandLayout.compute(480, 270, hand1, p1.orderMap(), p1.interactiveIds(), 0), 1_000L);

        // 情况 A：同窗口内已选的 red/5/1 消失，失效选牌被清理，剩余 red/6/1 序号前移为 1 并开始平滑重排。
        var hand2 = List.of(card("red/6/1"), card("red/7/1"), card("blue/9/1"));
        var snap2 = snapshot(1L, card("red/2/1"), hand2, List.of(card("red/6/1"), card("red/7/1")), true);
        var p2 = selection.evaluate(snap2);
        assertEquals(List.of("red/6/1"), selection.selectedIds());
        var target2 = CardHandLayout.compute(480, 270, hand2, p2.orderMap(), p2.interactiveIds(), 0);
        var midRemove = reorder.sample(ctx, target2, 1_000L);
        assertTrue(reorder.isAnimating(1_000L));
        assertEquals(1, slotOf(midRemove, "red/6/1").orderNumber());
        assertTrue(midRemove.slots().stream().noneMatch(s -> s.card().id().equals("red/5/1")));

        // 情况 B：移动途中切换决策窗口（如超时或换回合），所有选牌立即失效并平滑回落至 baseY。
        long turnChangeTime = 1_060L;
        var snapNextTurn = snapshot(2L, card("red/2/1"), hand2, List.of(), true);
        var pNext = selection.evaluate(snapNextTurn);
        assertFalse(selection.hasSelection());
        var targetNext = CardHandLayout.compute(480, 270, hand2, pNext.orderMap(), pNext.interactiveIds(), 0);
        var onTurnChange = reorder.sample(ctx, targetNext, turnChangeTime);
        assertFalse(slotOf(onTurnChange, "red/6/1").selected());
        assertEquals(0, slotOf(onTurnChange, "red/6/1").orderNumber());
        // 刚切换瞬间仍在抬起位置，随后 180ms 内平滑落回 baseY。
        assertEquals(targetNext.baseY() - CardHandLayout.SELECTED_LIFT, slotOf(onTurnChange, "red/6/1").y());
        var afterDrop = reorder.sample(ctx, targetNext, turnChangeTime + HandReorder.DURATION_MS);
        assertEquals(targetNext.baseY(), slotOf(afterDrop, "red/6/1").y());
        assertFalse(reorder.isAnimating(turnChangeTime + HandReorder.DURATION_MS));
    }

    @Test
    public void retargetsSmoothlyAndClampsOutOfOrderClock() {
        var reorder = new HandReorder();
        var ctx = new HandReorder.Context(TABLE_ID, ROUND_ID, 0, 480, 270);
        var handA = List.of(card("red/5/1"), card("blue/5/1"), card("green/5/1"));
        var handB = List.of(card("red/5/1"), card("blue/5/1"));
        var handC = List.of(card("red/5/1"), card("yellow/5/1"), card("blue/5/1"), card("green/5/1"));

        var layoutA = CardHandLayout.compute(480, 270, handA, Map.of(), Set.of(), 0);
        var layoutB = CardHandLayout.compute(480, 270, handB, Map.of(), Set.of(), 0);
        var layoutC = CardHandLayout.compute(480, 270, handC, Map.of(), Set.of(), 0);

        reorder.sample(ctx, layoutA, 1_000L);
        reorder.sample(ctx, layoutB, 1_000L);

        // 异常倒退时间戳不得越界或产生 NaN，保持起点位置。
        var clamped = reorder.sample(ctx, layoutB, 900L);
        assertEquals(slotOf(layoutA, "red/5/1").x(), slotOf(clamped, "red/5/1").x());

        // 中途连续变更为 layoutC，衔接瞬间坐标与上一采样完全一致。
        var midB = reorder.sample(ctx, layoutB, 1_090L);
        int redXAtRetarget = slotOf(midB, "red/5/1").x();
        var startC = reorder.sample(ctx, layoutC, 1_090L);
        assertEquals(redXAtRetarget, slotOf(startC, "red/5/1").x());

        var settledC = reorder.sample(ctx, layoutC, 1_090L + HandReorder.DURATION_MS);
        assertEquals(slotOf(layoutC, "red/5/1").x(), slotOf(settledC, "red/5/1").x());
        assertFalse(reorder.isAnimating(1_090L + HandReorder.DURATION_MS));
    }

    @Test
    public void snapsOnContextChangeOrResetAndShiftsWithManualScroll() {
        var reorder = new HandReorder();
        var ctx1 = new HandReorder.Context(TABLE_ID, ROUND_ID, 0, 480, 270);
        var hand1 = List.of(card("red/5/1"), card("blue/5/1"), card("green/5/1"));
        var hand2 = List.of(card("red/5/1"), card("blue/5/1"));

        var layout1 = CardHandLayout.compute(480, 270, hand1, Map.of(), Set.of(), 0);
        var layout2 = CardHandLayout.compute(480, 270, hand2, Map.of(), Set.of(), 0);

        // 切局、切桌、切席位、改窗口尺寸或 reset 都直接对齐，不跨场景滑行。
        reorder.sample(ctx1, layout1, 1_000L);
        var newRoundCtx = new HandReorder.Context(TABLE_ID, new UUID(99, 1), 0, 480, 270);
        var snappedRound = reorder.sample(newRoundCtx, layout2, 1_000L);
        assertFalse(reorder.isAnimating(1_000L));
        assertEquals(slotOf(layout2, "red/5/1").x(), slotOf(snappedRound, "red/5/1").x());

        var resizedCtx = new HandReorder.Context(TABLE_ID, new UUID(99, 1), 0, 640, 360);
        var resizedTarget = CardHandLayout.compute(640, 360, hand1, Map.of(), Set.of(), 0);
        var snappedResize = reorder.sample(resizedCtx, resizedTarget, 1_050L);
        assertFalse(reorder.isAnimating(1_050L));
        assertEquals(slotOf(resizedTarget, "red/5/1").x(), slotOf(snappedResize, "red/5/1").x());

        reorder.reset();
        var afterReset = reorder.sample(ctx1, layout2, 1_100L);
        assertFalse(reorder.isAnimating(1_100L));
        assertEquals(slotOf(layout2, "red/5/1").x(), slotOf(afterReset, "red/5/1").x());

        // 手动滚轮滚动时同步平移轨迹：即时响应滚动且不打断正在进行的重排。
        var many = StandardDeck.cards().subList(0, 26);
        var scrollCtx = new HandReorder.Context(TABLE_ID, ROUND_ID, 0, 320, 240);
        var manyFull = CardHandLayout.compute(320, 240, many, Map.of(), Set.of(), 0);
        assertTrue(manyFull.canScroll());
        reorder.sample(scrollCtx, manyFull, 2_000L);

        var manyMinusFirst = many.subList(1, many.size());
        var targetScroll0 = CardHandLayout.compute(320, 240, manyMinusFirst, Map.of(), Set.of(), 0);
        var trackedId = targetScroll0.slots().get(0).card().id();
        reorder.sample(scrollCtx, targetScroll0, 2_000L);
        int xBeforeWheel = slotOf(reorder.sample(scrollCtx, targetScroll0, 2_060L), trackedId).x();

        int wheelDelta = 24;
        reorder.shiftHorizontal(-wheelDelta);
        var targetScroll24 = CardHandLayout.compute(320, 240, manyMinusFirst, Map.of(), Set.of(), wheelDelta);
        var afterWheel = reorder.sample(scrollCtx, targetScroll24, 2_060L);
        assertEquals(xBeforeWheel - wheelDelta, slotOf(afterWheel, trackedId).x());
        assertTrue(reorder.isAnimating(2_060L));

        var settledAfterWheel = reorder.sample(scrollCtx, targetScroll24, 2_000L + HandReorder.DURATION_MS);
        assertEquals(slotOf(targetScroll24, trackedId).x(), slotOf(settledAfterWheel, trackedId).x());
        assertFalse(reorder.isAnimating(2_000L + HandReorder.DURATION_MS));
    }

    @Test
    public void hoverToSelectedGlidesFromHoverHeightWithoutDroppingAndBottomEdgeNeverFlickers() {
        var reorder = new HandReorder();
        var ctx = new HandReorder.Context(TABLE_ID, ROUND_ID, 0, 480, 270);
        var hand = List.of(card("red/5/1"), card("blue/5/1"), card("green/9/1"));
        var unselectedTarget = CardHandLayout.compute(480, 270, hand, Map.of(), Set.of("red/5/1", "blue/5/1"), 0);
        int baseY = unselectedTarget.baseY();

        // 1) 静止基线：所有牌位于 baseY。
        reorder.sample(ctx, unselectedTarget, null, 1_000L);
        var redSlot = slotOf(unselectedTarget, "red/5/1");
        double mouseX = redSlot.x() + 12;
        double bottomEdgeY = baseY + CardHandLayout.CARD_HEIGHT - 2; // 牌底最后 2px，用于检查防抖动。

        // 2) 鼠标移到牌底边缘：触发悬停上浮，180ms 后停在 baseY - HOVER_LIFT，且底部边缘持续命中不抖动。
        assertEquals(Optional.of("red/5/1"), reorder.hoverHitTest(ctx, unselectedTarget, mouseX, bottomEdgeY, 1_000L));
        var hoverStart = reorder.sample(ctx, unselectedTarget, "red/5/1", 1_000L);
        assertEquals(baseY, slotOf(hoverStart, "red/5/1").y());
        var hoverSettled = reorder.sample(ctx, unselectedTarget, "red/5/1", 1_000L + HandReorder.DURATION_MS);
        int hoverY = baseY - CardHandLayout.HOVER_LIFT;
        assertEquals(hoverY, slotOf(hoverSettled, "red/5/1").y());
        assertEquals("悬停上浮后底边 2px 仍应保持命中，不得反复闪烁",
                Optional.of("red/5/1"),
                reorder.hoverHitTest(ctx, unselectedTarget, mouseX, bottomEdgeY, 1_000L + HandReorder.DURATION_MS));

        // 3) 悬停状态下点击选中：必须直接从 baseY - HOVER_LIFT 继续向上滑到 baseY - SELECTED_LIFT，绝不掉回 baseY。
        var selectedTarget = CardHandLayout.compute(480, 270, hand,
                Map.of("red/5/1", 1), Set.of("red/5/1", "blue/5/1"), 0);
        long selectAt = 1_300L;
        var onSelect = reorder.sample(ctx, selectedTarget, "red/5/1", selectAt);
        assertEquals(hoverY, slotOf(onSelect, "red/5/1").y());
        int prevY = hoverY;
        for (long dt = 15L; dt <= HandReorder.DURATION_MS; dt += 15L) {
            int y = slotOf(reorder.sample(ctx, selectedTarget, "red/5/1", selectAt + dt), "red/5/1").y();
            assertTrue("选中动画必须单调向上，不得掉回底部: y=" + y + " prev=" + prevY, y <= prevY);
            prevY = y;
        }
        assertEquals(baseY - CardHandLayout.SELECTED_LIFT, prevY);

        // 4) 选中且仍悬停时点击取消选中：直接从 baseY - SELECTED_LIFT 平滑落回 hoverY（不向上反跳）。
        long deselectAt = 1_600L;
        var onDeselect = reorder.sample(ctx, unselectedTarget, "red/5/1", deselectAt);
        assertEquals(baseY - CardHandLayout.SELECTED_LIFT, slotOf(onDeselect, "red/5/1").y());
        var midDeselect = reorder.sample(ctx, unselectedTarget, "red/5/1", deselectAt + HandReorder.DURATION_MS / 2);
        assertTrue(slotOf(midDeselect, "red/5/1").y() > baseY - CardHandLayout.SELECTED_LIFT);
        assertTrue(slotOf(midDeselect, "red/5/1").y() < hoverY);
        var settledDeselect = reorder.sample(ctx, unselectedTarget, "red/5/1", deselectAt + HandReorder.DURATION_MS);
        assertEquals(hoverY, slotOf(settledDeselect, "red/5/1").y());

        // 5) 移开鼠标后从 hoverY 平滑落回 baseY；不可交互牌悬停不上浮。
        long leaveAt = 1_900L;
        reorder.sample(ctx, unselectedTarget, null, leaveAt);
        assertEquals(baseY, slotOf(reorder.sample(ctx, unselectedTarget, null, leaveAt + HandReorder.DURATION_MS),
                "red/5/1").y());
        var disabledHover = reorder.sample(ctx, unselectedTarget, "green/9/1", 2_200L + HandReorder.DURATION_MS);
        assertEquals(baseY, slotOf(disabledHover, "green/9/1").y());
    }

    private static CardHandLayout.Slot slotOf(CardHandLayout layout, String cardId) {
        return layout.slots().stream()
                .filter(s -> s.card().id().equals(cardId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("未找到手牌槽位: " + cardId));
    }

    private static Card card(String id) {
        String[] p = id.split("/");
        CardColor color = CardColor.valueOf(p[0].toUpperCase());
        int copy = Integer.parseInt(p[2]);
        return switch (p[1]) {
            case "reverse" -> new Card(color, CardKind.REVERSE, -1, copy);
            case "skip" -> new Card(color, CardKind.SKIP, -1, copy);
            case "draw_two" -> new Card(color, CardKind.DRAW_TWO, -1, copy);
            case "clear_color" -> new Card(color, CardKind.CLEAR_COLOR, -1, copy);
            case "wild" -> new Card(CardColor.NONE, CardKind.WILD, -1, copy);
            case "wild_draw_four" -> new Card(CardColor.NONE, CardKind.WILD_DRAW_FOUR, -1, copy);
            case "shield" -> new Card(CardColor.NONE, CardKind.SHIELD, -1, copy);
            case "lightning" -> new Card(CardColor.NONE, CardKind.LIGHTNING, -1, copy);
            default -> new Card(color, CardKind.NUMBER, Integer.parseInt(p[1]), copy);
        };
    }

    private static ColorCardsSnapshot snapshot(long decisionNumber, Card top, List<Card> hand,
                                               List<Card> playable, boolean combo) {
        var table = new Table(top, new TableColors(top.color(), top.color()), 40, 0, true, 0, 0, false, 30_000L, false);
        var decision = new Decision(new Token(ROUND_ID, decisionNumber, 0),
                Set.of(Action.PLAY, Action.DRAW), playable, combo, List.of());
        var personal = new Personal(0, hand, Optional.of(decision));
        var seats = List.of(
                new SeatEntry(0, PLAYER, "PlayerA", hand.size()),
                new SeatEntry(1, new UUID(0, 2), "PlayerB", 7));
        return new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, ROUND_ID, seats,
                Optional.of(table), Optional.of(personal), Optional.empty(), 0L, Optional.empty());
    }
}
