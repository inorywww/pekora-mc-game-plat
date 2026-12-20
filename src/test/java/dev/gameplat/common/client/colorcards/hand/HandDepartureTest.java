package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

public class HandDepartureTest {
    private static final UUID TABLE_ID = new UUID(52, 18);
    private static final UUID ROUND_ID = new UUID(52, 180);

    @Test
    public void hiddenCardIsNotPlayedButRemovingLastPageCardStillLeavesOneGhost() {
        var departure = new HandDeparture();
        var arrival = new HandArrival();
        var ctx = new HandReorder.Context(TABLE_ID, ROUND_ID, 0, 320, 240);
        var sorted = CardHandLayout.sortByColor(StandardDeck.cards());
        int cap = HandArea.capacity(320);
        var original = sorted.subList(1, cap + 1);
        var larger = sorted.subList(0, cap + 1);
        var smaller = sorted.subList(0, cap);
        var a = CardHandLayout.compute(320, 240, original, Map.of(), Set.of(), 0);
        var b = CardHandLayout.compute(320, 240, larger, Map.of(), Set.of(), 0);
        var c = CardHandLayout.compute(320, 240, larger, Map.of(), Set.of(), 1);
        var d = CardHandLayout.compute(320, 240, smaller, Map.of(), Set.of(), 1);
        departure.sample(ctx, arrival.apply(a, Optional.empty(), 0), 0);
        assertTrue(departure.sample(ctx, arrival.apply(b, Optional.empty(), 10), 10).isEmpty());
        assertTrue(departure.sample(ctx, arrival.apply(c, Optional.empty(), 20), 20).isEmpty());
        var frame = arrival.apply(d, Optional.empty(), 30);
        var ghosts = departure.sample(ctx, frame, 30);
        assertEquals(0, frame.layout().pages().page());
        assertEquals(1, ghosts.size());
        assertEquals(sorted.get(cap), ghosts.get(0).card());
        assertNotEquals(ghosts.get(0).card(), frame.clickTarget(ghosts.get(0).x() + 2, ghosts.get(0).y() + 2)
                .orElseThrow().card());
    }

    @Test
    public void confirmedSinglePlayLiftsAndFadesOutWithoutBlockingRemainingHand() {
        var reorder = new HandReorder();
        var arrival = new HandArrival();
        var departure = new HandDeparture();
        var ctx = new HandReorder.Context(TABLE_ID, ROUND_ID, 0, 480, 270);

        // 含同牌面两张副本 red/5/1 与 red/5/2，选中 red/5/1 等待服务端确认。
        var hand1 = List.of(card("red/5/1"), card("red/5/2"), card("blue/3/1"), card("green/9/1"));
        var target1 = CardHandLayout.compute(480, 270, hand1, Map.of("red/5/1", 1), Set.of("red/5/1", "red/5/2"), 0);
        var frame1 = arrival.apply(reorder.sample(ctx, target1, 1_000L), Optional.empty(), 1_000L);
        assertTrue(departure.sample(ctx, frame1, 1_000L).isEmpty());

        var selectedSlot = slotOf(frame1.layout(), "red/5/1");
        assertEquals(target1.baseY() - CardHandLayout.SELECTED_LIFT, selectedSlot.y());

        // 未确认（或被服务端拒绝导致手牌未变）时绝不产生离手残影。
        assertTrue(departure.sample(ctx, frame1, 1_050L).isEmpty());
        assertFalse(departure.isAnimating(1_050L));

        // 服务端确认打出 red/5/1，仅 red/5/1 产生离手残影，同牌面副本 red/5/2 平滑左移且保持可点选。
        var hand2 = List.of(card("red/5/2"), card("blue/3/1"), card("green/9/1"));
        var target2 = CardHandLayout.compute(480, 270, hand2, Map.of(), Set.of("red/5/2"), 0);
        var frame2Start = arrival.apply(reorder.sample(ctx, target2, 1_100L), Optional.empty(), 1_100L);
        var ghostsAtStart = departure.sample(ctx, frame2Start, 1_100L);
        assertEquals(1, ghostsAtStart.size());
        assertTrue(departure.isAnimating(1_100L));

        var g0 = ghostsAtStart.get(0);
        assertEquals("red/5/1", g0.card().id());
        assertEquals(selectedSlot.x(), g0.x());
        assertEquals(selectedSlot.y(), g0.y());
        assertEquals(1.0f, g0.alpha(), 1e-4f);

        // 中点：向上抬起一半距离（13px）、透明度 0.5，且不影响剩余手牌的命中判定。
        long mid = 1_100L + HandDeparture.DURATION_MS / 2;
        var frame2Mid = arrival.apply(reorder.sample(ctx, target2, mid), Optional.empty(), mid);
        var ghostsAtMid = departure.sample(ctx, frame2Mid, mid);
        assertEquals(1, ghostsAtMid.size());
        var gMid = ghostsAtMid.get(0);
        assertEquals(selectedSlot.y() - HandDeparture.LIFT_DISTANCE / 2, gMid.y());
        assertEquals(0.5f, gMid.alpha(), 1e-4f);

        var remainingCopy = slotOf(frame2Mid.layout(), "red/5/2");
        assertEquals("red/5/2", frame2Mid.layout()
                .hitTest(remainingCopy.x() + 10, remainingCopy.y() + 20).orElseThrow().card().id());

        // 到达 220ms 后淡出结束并清理残影。
        long end = 1_100L + HandDeparture.DURATION_MS;
        var frame2End = arrival.apply(reorder.sample(ctx, target2, end), Optional.empty(), end);
        assertTrue(departure.sample(ctx, frame2End, end).isEmpty());
        assertFalse(departure.isAnimating(end));
    }

    @Test
    public void resetsOnContextChangeAndClampsClock() {
        var arrival = new HandArrival();
        var departure = new HandDeparture();
        var ctx = new HandReorder.Context(TABLE_ID, ROUND_ID, 0, 480, 270);

        var hand1 = List.of(card("red/5/1"), card("blue/3/1"), card("green/9/1"));
        var hand2 = List.of(card("blue/3/1"), card("green/9/1"));
        var frame1 = arrival.apply(CardHandLayout.compute(480, 270, hand1, Map.of(), Set.of(), 0),
                Optional.empty(), 1_000L);
        var frame2 = arrival.apply(CardHandLayout.compute(480, 270, hand2, Map.of(), Set.of(), 0),
                Optional.empty(), 1_000L);

        departure.sample(ctx, frame1, 1_000L);
        var started = departure.sample(ctx, frame2, 1_000L);
        assertEquals(1, started.size());
        int originX = started.get(0).x();
        int originY = started.get(0).y();

        // 异常倒退时钟不得产生负抬起或越界透明度。
        var clamped = departure.sample(ctx, frame2, 900L);
        assertEquals(1, clamped.size());
        assertEquals(originY, clamped.get(0).y());
        assertEquals(1.0f, clamped.get(0).alpha(), 1e-4f);

        assertEquals(originX, departure.sample(ctx, frame2, 1_050L).get(0).x());

        // 切换局次/窗口尺寸/reset 立即清理残影。
        var nextRoundCtx = new HandReorder.Context(TABLE_ID, new UUID(99, 1), 0, 480, 270);
        assertTrue(departure.sample(nextRoundCtx, frame2, 1_060L).isEmpty());
        assertFalse(departure.isAnimating(1_060L));

        departure.reset();
        // 开局尚未淡入（alpha=0）的不可见牌即使移除也不生成残影。
        var hiddenFrame = arrival.apply(CardHandLayout.compute(480, 270, hand1, Map.of(), Set.of(), 0),
                Optional.of(new float[]{0f, 1f, 1f}), 2_000L);
        departure.sample(ctx, hiddenFrame, 2_000L);
        assertTrue(departure.sample(ctx, frame2, 2_050L).isEmpty());
    }

    private static CardHandLayout.Slot slotOf(CardHandLayout layout, String cardId) {
        return layout.slots().stream()
                .filter(s -> s.card().id().equals(cardId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("未找到手牌槽位: " + cardId));
    }

    private static Card card(String id) {
        return StandardDeck.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }
}
