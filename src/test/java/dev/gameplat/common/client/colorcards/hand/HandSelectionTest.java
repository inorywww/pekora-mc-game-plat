package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.gameplat.common.client.colorcards.hand.HandSamples.*;
import static org.junit.Assert.*;

public class HandSelectionTest {
    @Test
    public void handSelectionTracksOrderIncompleteStraightInvalidMidRemovalAndWindowReset() {
        var hand = List.of(card("red/5/1"), card("red/6/1"), card("red/7/1"), card("blue/5/1"), card("green/9/1"));
        var snap = normalSnapshot(1L, card("red/3/1"), hand,
                List.of(card("red/5/1"), card("red/6/1"), card("red/7/1")), true);
        var selection = new HandSelection();

        // 选红 5 -> 可单出，同时红 6、蓝 5 成为合法下一张候选。
        assertTrue(selection.toggle(snap, card("red/5/1")));
        var p1 = selection.evaluate(snap);
        assertTrue(p1.canSubmit());
        assertEquals(PlaySelection.Status.SINGLE, p1.status());
        assertTrue(p1.interactiveIds().contains("red/6/1"));
        assertTrue(p1.interactiveIds().contains("blue/5/1"));
        assertFalse(selection.toggle(snap, card("green/9/1")));

        // 继续选红 6 -> 顺子缺第三张（NEEDS_THIRD），保留选择但禁止提交，高亮红 7。
        assertTrue(selection.toggle(snap, card("red/6/1")));
        var p2 = selection.evaluate(snap);
        assertFalse(p2.canSubmit());
        assertEquals(PlaySelection.Status.NEEDS_THIRD, p2.status());
        assertEquals(Set.of("red/7/1"), p2.interactiveIds());

        // 补选红 7 -> 合法三张顺子，按序 1-2-3，末牌红 7。
        assertTrue(selection.toggle(snap, card("red/7/1")));
        var p3 = selection.evaluate(snap);
        assertTrue(p3.canSubmit());
        assertEquals(PlaySelection.Status.STRAIGHT, p3.status());
        assertEquals(Map.of("red/5/1", 1, "red/6/1", 2, "red/7/1", 3), p3.orderMap());
        assertEquals("red/7/1", p3.finalCard().orElseThrow().id());

        // 取消中间牌红 6 -> 剩余红 5、红 7 序号前移为 1、2，保留选择但判定非法组合并禁用出牌。
        assertTrue(selection.toggle(snap, card("red/6/1")));
        var broken = selection.evaluate(snap);
        assertFalse(broken.canSubmit());
        assertEquals(PlaySelection.Status.INVALID_COMBINATION, broken.status());
        assertEquals(Map.of("red/5/1", 1, "red/7/1", 2), broken.orderMap());

        // 切换决策窗口号（例如超时或换回合）自动清除失效选择。
        var nextWindow = normalSnapshot(2L, card("red/3/1"), hand,
                List.of(card("red/5/1"), card("red/6/1"), card("red/7/1")), true);
        assertFalse(selection.evaluate(nextWindow).canSubmit());
        assertFalse(selection.hasSelection());

        // 非组合模式（例如防御/摸后单出）点击另一张合法牌自动切换单选。
        var singleOnly = normalSnapshot(3L, card("red/3/1"), hand,
                List.of(card("red/5/1"), card("red/6/1")), false);
        assertTrue(selection.toggle(singleOnly, card("red/5/1")));
        assertEquals(List.of("red/5/1"), selection.selectedIds());
        assertTrue(selection.toggle(singleOnly, card("red/6/1")));
        assertEquals(List.of("red/6/1"), selection.selectedIds());
        assertTrue(selection.evaluate(singleOnly).canSubmit());
    }

    @Test
    public void appendBeforeReplaceAndNeverReplaceAMultiSelection() {
        var a = card("red/5/1");
        var b = card("red/6/1");
        var c = card("red/7/1");
        var other = card("red/skip/1");
        var hand = List.of(a, b, c, other);
        var snap = normalSnapshot(1, card("red/3/1"), hand, hand, true);
        var selection = new HandSelection();
        assertTrue(selection.toggle(snap, other));
        assertTrue(selection.toggle(snap, a));
        assertEquals(List.of(a.id()), selection.selectedIds());
        assertTrue(selection.evaluate(snap).appendable(b.id()));
        assertTrue(selection.evaluate(snap).replacements().contains(c.id()));
        assertFalse(selection.evaluate(snap).appendable(c.id()));
        assertTrue(selection.toggle(snap, b));
        assertFalse(selection.toggle(snap, other));
        assertEquals(List.of(a.id(), b.id()), selection.selectedIds());
        assertTrue(selection.toggle(snap, b));
        assertTrue(selection.evaluate(snap).appendable(b.id()));
        assertTrue(selection.toggle(snap, other));
        assertFalse(selection.evaluate(snap).appendable(b.id()));
        assertEquals(List.of(other.id()), selection.selectedIds());
    }

    @Test
    public void twoConsecutiveSinglesWithoutThirdReplaceInsteadOfStartingDeadEnd() {
        var a = card("red/5/1");
        var b = card("red/6/1");
        var hand = List.of(a, b);
        var snap = normalSnapshot(1, card("red/3/1"), hand, hand, true);
        var selection = new HandSelection();
        assertTrue(selection.toggle(snap, a));
        assertTrue(selection.toggle(snap, b));
        assertEquals(List.of(b.id()), selection.selectedIds());
    }

    @Test
    public void clearAcrossPagesPreservesFunctionsAndDoesNotSubmitAutomaticCards() {
        var hand = StandardDeck.cards();
        var clear = card("red/clear_color/1");
        var snap = normalSnapshot(1, card("red/3/1"), hand, hand, true);
        var sel = new HandSelection();
        assertTrue(sel.toggle(snap, clear));
        var p = sel.evaluate(snap);
        assertEquals(21, p.outcome().clearCount());
        assertFalse(p.outcome().winning());
        assertEquals(20, p.outcome().automatic().size());
        assertFalse(sel.toggle(snap, card("red/0/1")));
        assertEquals(List.of(clear.id()), sel.selectedIds());
        assertFalse(p.outcome().automatic().contains("red/reverse/1"));
        assertFalse(p.outcome().automatic().contains("blue/0/1"));
        var layout = CardHandLayout.compute(320, 240, hand, p.orderMap(), p.interactiveIds(), 0, p.outcome().automatic());
        assertEquals(Set.of(0, 1), layout.pages().selectedPages());
        assertTrue(layout.slots().stream().noneMatch(CardHandLayout.Slot::selected));
        assertTrue(sel.toggle(snap, clear));
        assertTrue(sel.evaluate(snap).outcome().automatic().isEmpty());
    }

    @Test
    public void predictsVictoryOnlyForCompletePlaysIncludingClear() {
        for (String id : List.of("red/reverse/1", "red/draw_two/1", "none/wild_draw_four/1",
                "none/lightning/1", "none/shield/1", "red/clear_color/1")) {
            var hand = List.of(card(id));
            var snap = normalSnapshot(1, card("red/3/1"), hand, hand, true);
            var selection = new HandSelection();
            selection.toggle(snap, hand.get(0));
            assertTrue(selection.evaluate(snap).outcome().winning());
        }
        var run = List.of(card("red/4/1"), card("red/5/1"), card("red/6/1"));
        var snap = normalSnapshot(1, card("red/3/1"), run, run, true);
        var sel = new HandSelection();
        sel.toggle(snap, run.get(0));
        sel.toggle(snap, run.get(1));
        assertFalse(sel.evaluate(snap).outcome().winning());
        sel.toggle(snap, run.get(2));
        assertTrue(sel.evaluate(snap).outcome().winning());
        sel.toggle(snap, run.get(1));
        assertFalse(sel.evaluate(snap).outcome().winning());
        var clear = card("red/clear_color/1");
        var result = PlayOutcome.predict(List.of(clear, run.get(0), run.get(1)), List.of(clear), true);
        assertTrue(result.winning());
        assertEquals(3, result.clearCount());
    }
}
