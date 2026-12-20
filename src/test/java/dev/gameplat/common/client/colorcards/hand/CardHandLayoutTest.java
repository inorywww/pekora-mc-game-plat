package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import net.minecraft.core.BlockPos;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.hand.HandSamples.*;
import static org.junit.Assert.*;

public class CardHandLayoutTest {
    @Test
    public void sortByColorOrdersDeterministicallyWithoutAlteringSelectionNumbers() {
        var hand = List.of(
                card("none/wild/1"), card("green/2/1"), card("red/5/2"),
                card("blue/reverse/1"), card("red/5/1"), card("yellow/0/1"));
        var sorted = CardHandLayout.sortByColor(hand);
        assertEquals(List.of("red/5/1", "red/5/2", "yellow/0/1", "blue/reverse/1", "green/2/1", "none/wild/1"),
                sorted.stream().map(Card::id).toList());

        var layout = CardHandLayout.compute(480, 270, hand,
                Map.of("none/wild/1", 1, "red/5/1", 2), Set.of("red/5/1", "none/wild/1"), 0);
        var redSlot = layout.slots().get(0);
        var wildSlot = layout.slots().get(5);
        assertEquals(2, redSlot.orderNumber());
        assertEquals(1, wildSlot.orderNumber());
        assertEquals(layout.baseY() - CardHandLayout.SELECTED_LIFT, redSlot.y());
        assertEquals(layout.baseY() - CardHandLayout.SELECTED_LIFT, wildSlot.y());
    }

    @Test
    public void overlapPagingAndRightToLeftHitTestMatchRenderedBounds() {
        var many = StandardDeck.cards().subList(0, 28);
        var layout = CardHandLayout.compute(320, 240, many,
                Map.of(CardHandLayout.sortByColor(many).get(2).id(), 1), Set.of(), 9999);
        assertTrue(layout.pages().count() > 1);
        assertEquals(layout.pages().count() - 1, layout.pages().page());
        // 相邻牌步进不小于最小可读步进。
        assertTrue(layout.slots().get(1).x() - layout.slots().get(0).x() >= CardHandLayout.MIN_STEP);

        // 首页测试重叠区域自右向左优先命中上层牌。
        var startLayout = CardHandLayout.compute(320, 240, many, Map.of(), Set.of(), 0);
        var first = startLayout.slots().get(0);
        var second = startLayout.slots().get(1);
        int overlapX = second.x() + 2;
        int midY = first.y() + 10;
        assertEquals(second.card(), startLayout.hitTest(overlapX, midY).orElseThrow().card());
        // 仅属于第一张牌的左侧暴露区命中第一张牌。
        assertEquals(first.card(), startLayout.hitTest(first.x() + 2, midY).orElseThrow().card());
        // 视口之外不得命中。
        assertTrue(startLayout.hitTest(startLayout.viewportLeft() - 1, midY).isEmpty());
        assertTrue(startLayout.hitTest(startLayout.viewportRight(), midY).isEmpty());

        // 选中牌上移后的顶部露出区域仍精确命中该牌。
        var liftedCard = CardHandLayout.sortByColor(many).get(1);
        var liftedLayout = CardHandLayout.compute(320, 240, many, Map.of(liftedCard.id(), 1), Set.of(), 0);
        var liftedSlot = liftedLayout.slots().get(1);
        assertEquals(liftedCard, liftedLayout.hitTest(liftedSlot.x() + 4, liftedSlot.y() + 2).orElseThrow().card());
    }

    @Test
    public void duplicateFacesRetainClickOrderOnlyInSameSeatAndWindow() {
        var selection = new HandSelection();
        var hand = List.of(card("red/5/1"), card("red/5/2"));
        var snap = normalSnapshot(3, card("red/2/1"), hand, hand, true);
        assertTrue(selection.toggle(snap, hand.get(1)));
        assertTrue(selection.toggle(snap, hand.get(0)));
        selection.sync(snap);
        assertEquals(List.of("red/5/2", "red/5/1"), selection.selectedIds());
        var next = new Decision(new Token(ROUND_ID, 3, 1), Set.of(Action.PLAY), hand, true, List.of());
        selection.sync(new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, ROUND_ID,
                List.of(new SeatEntry(1, PLAYER, "Alice", 2)), snap.table(),
                Optional.of(new Personal(1, hand, Optional.of(next))), Optional.empty(), 0L, Optional.empty()));
        assertFalse(selection.hasSelection());
        assertTrue(selection.toggle(snap, hand.get(0)));
        selection.sync(new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, UUID.randomUUID(),
                snap.seats(), snap.table(), snap.personal(), Optional.empty(), 0L, Optional.empty()));
        assertFalse(selection.hasSelection());
    }

    @Test
    public void selectedPagesFollowPhysicalCardsAcrossResizeAndCancellation() {
        var cards = StandardDeck.cards();
        var red = card("red/5/1");
        var blue = card("blue/5/1");
        var snapshot = normalSnapshot(1, card("red/2/1"), cards, List.of(red, blue), true);
        var selection = new HandSelection();
        assertTrue(selection.toggle(snapshot, red));
        assertTrue(selection.toggle(snapshot, blue));
        var preview = selection.evaluate(snapshot);
        var first = CardHandLayout.compute(320, 240, cards, preview.orderMap(), Set.of(), 0);
        assertEquals(2, first.pages().selectedPages().size());
        int other = first.pages().selectedPages().stream().filter(n -> n > 0).findFirst().orElseThrow();
        var second = CardHandLayout.compute(320, 240, cards, preview.orderMap(), Set.of(), other);
        assertEquals(2, second.slots().stream().filter(s -> s.card().equals(blue)).findFirst().orElseThrow().orderNumber());
        assertTrue(selection.toggle(snapshot, blue));
        var resized = CardHandLayout.compute(640, 480, cards, selection.evaluate(snapshot).orderMap(), Set.of(), other);
        assertEquals(Set.of(0), resized.pages().selectedPages());
        assertEquals(resized.pages().count() - 1, resized.pages().page());
        var single = CardHandLayout.compute(320, 240, List.of(red), Map.of(), Set.of(), other);
        assertEquals(0, single.pageAt(318, single.baseY()));
    }

    @Test
    public void everyCardIsReachableWithoutWheelInSmallWindow() {
        var hand = StandardDeck.cards();
        var seen = new java.util.HashSet<String>();
        int offset = 0;
        for (int page = 0; page < hand.size(); page++) {
            var layout = CardHandLayout.compute(320, 240, hand, Map.of(), Set.of(), offset);
            for (int x = 12; x < 308; x++) {
                layout.hitTest(x, layout.baseY() + 8).ifPresent(slot -> seen.add(slot.card().id()));
            }
            assertEquals(offset, layout.pageAt(315, 10));
            if (offset > 0) assertTrue(layout.pageAt(4, layout.baseY()) < offset);
            if (offset == layout.pages().count() - 1) break;
            offset = layout.pageAt(315, layout.baseY());
        }
        assertEquals(hand.size(), seen.size());
    }
}
