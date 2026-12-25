package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.Rank;
import dev.gameplat.engine.games.doudizhu.round.Action;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.doudizhu.round.Action.PASS;
import static dev.gameplat.engine.games.doudizhu.round.Action.PLAY;
import static org.junit.Assert.*;

public class MatchInputTest {
    private final MatchInput input = new MatchInput();

    private static List<PokerCard> cards(String ranks) {
        return cards(ranks, List.of());
    }

    private static List<PokerCard> cards(String ranks, List<PokerCard> excluded) {
        var cards = new ArrayList<PokerCard>();
        for (char symbol : ranks.toCharArray()) {
            Rank rank = Rank.values()["3456789TJQKA2小大".indexOf(symbol)];
            cards.add(PokerCard.deck().stream().filter(c -> c.rank() == rank && !cards.contains(c) && !excluded.contains(c))
                    .findFirst().orElseThrow());
        }
        return cards.stream().sorted(PokerCard.HAND_ORDER).toList();
    }

    private static DoudizhuView view(String hand, String target, String phase, long window, Action... actions) {
        var held = cards(hand);
        var board = new DoudizhuBoard(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(0, 1), new UUID(0, 2), phase, false, 10, 1, 1, 1, 0,
                List.of(), cards(target, held), List.of());
        return new DoudizhuView(board, 0, held, Set.of(actions), window, 8,
                false, true, true, List.of(), Optional.empty());
    }

    private static DoudizhuView follow(String hand, String target) {
        return view(hand, target, "FOLLOW", 6, PLAY, PASS);
    }

    private void drag(DoudizhuView view, int first, int last) {
        input.startDrag(view, first);
        input.drag(view, last);
        input.releaseDrag(view);
    }

    @Test
    public void clickTogglesOnceAndDragCanCrossAnchorWithoutLosingPriorChoices() {
        var view = view("345678", "", "LEAD", 3, PLAY);
        drag(view, 1, 1);
        assertEquals(cards("7"), input.selected());
        drag(view, 1, 1);
        assertTrue(input.selected().isEmpty());
        drag(view, 4, 4);
        input.startDrag(view, 2);
        input.drag(view, 5);
        assertEquals(Set.copyOf(cards("3456")), Set.copyOf(input.selected()));
        assertTrue(input.dragging(5));
        input.drag(view, 0);
        assertTrue(input.dragging(0));
        assertFalse(input.dragging(5));
        assertEquals(Set.copyOf(cards("4678")), Set.copyOf(input.selected()));
        input.cancelDrag();
        assertEquals(cards("4"), input.selected());
        assertFalse(input.dragging(2));
    }

    @Test
    public void startingOnSelectedCardErasesTheRangeAndBacktrackingRestoresIt() {
        var view = view("345678", "", "LEAD", 3, PLAY);
        drag(view, 0, 5);
        assertTrue(input.canPlay(view));
        input.startDrag(view, 5);
        input.drag(view, 0);
        assertTrue(input.selected().isEmpty());
        input.drag(view, 3);
        input.releaseDrag(view);
        assertEquals(cards("678"), input.selected());
        assertFalse(input.dragging(4));
    }

    @Test
    public void assistRecognizesOneRankSequenceOnlyOnReleaseAndRespectsManualSuit() {
        var view = follow("455678", "34567");
        var secondFive = view.hand().get(4);
        input.toggle(view, secondFive);
        input.startDrag(view, 5);
        input.drag(view, 0);
        assertEquals(6, input.selected().size());
        assertFalse(input.canPlay(view));
        input.releaseDrag(view);
        assertEquals(5, input.selected().size());
        assertTrue(input.selected(secondFive));
        assertFalse(input.selected(view.hand().get(3)));
        assertTrue(input.canPlay(view));
        input.clear();
        var pairs = follow("4455666", "334455");
        drag(pairs, 0, 6);
        assertEquals(cards("445566"), input.selected());
        assertTrue(input.canPlay(pairs));
    }

    @Test
    public void assistanceNeverSearchesOutsideTheFinalDragRange() {
        var view = follow("4556789", "34567");
        input.startDrag(view, 6);
        input.drag(view, 0);
        input.drag(view, 2);
        input.releaseDrag(view);
        assertEquals(cards("45567"), input.selected());
        assertFalse(input.canPlay(view));
        input.clear();
        drag(view, 6, 1);
        assertEquals(cards("45678"), input.selected());
        assertTrue(input.canPlay(view));
        input.clear();
        input.toggle(view, view.hand().get(0));
        drag(view, 6, 1);
        assertEquals(view.hand(), input.selected());
    }

    @Test
    public void assistDropsOnlyDuplicatesNeverAnExtraRankOrJoker() {
        for (var view : List.of(follow("345678", "34567"), follow("4556782", "34567"),
                follow("45678小大", "34567"), follow("3445566", "334455"))) {
            input.clear();
            drag(view, 0, view.hand().size() - 1);
            assertEquals(view.hand(), input.selected());
            assertFalse(input.canPlay(view));
        }
    }

    @Test
    public void noTrimmingForMultipleOrMissingSolutionsLeadOrNonSequence() {
        for (var view : List.of(follow("4556789", "34567"), follow("44556677", "334455"),
                follow("344567", "34567"), follow("455678", "45678"), follow("555", "33"),
                follow("QQQKKKAAA", "333444"), view("455678", "", "LEAD", 4, PLAY))) {
            input.clear();
            drag(view, 0, view.hand().size() - 1);
            assertEquals(view.hand(), input.selected());
        }
    }

    @Test
    public void bombInsideOrPartlyOutsideDragBlocksAssistanceButNotManualSplitting() {
        var view = follow("45678888", "34567");
        drag(view, 0, 7);
        assertEquals(view.hand(), input.selected());
        assertFalse(input.splitsBomb(view));
        input.clear();
        drag(view, 7, 2);
        assertEquals(view.hand().subList(2, 8), input.selected());
        assertTrue(input.splitsBomb(view));
        input.clear();
        drag(view, 7, 3);
        assertTrue(input.splitsBomb(view));
        assertTrue(input.canPlay(view));
        input.clear();
        var rocket = view("2小大", "", "LEAD", 5, PLAY);
        input.toggle(rocket, rocket.hand().get(0));
        assertTrue(input.splitsBomb(rocket));
        assertTrue(input.canPlay(rocket));
        input.toggle(rocket, rocket.hand().get(1));
        assertFalse(input.splitsBomb(rocket));
        assertTrue(input.canPlay(rocket));
    }

    @Test
    public void localPreselectionRequiresHeldInspectAndAnActivePlayingPhase() {
        for (String phase : List.of("DEAL", "CALL", "ROB", "REVEAL", "DOUBLE", "SHOW_DOUBLES", "FINISH")) {
            var view = view("3456", "", phase, 1);
            input.inspect(true);
            assertFalse(input.canInspect(view));
            assertFalse(input.selectable(view));
            assertFalse(input.pointer(view));
            drag(view, 0, 2);
            assertTrue(input.selected().isEmpty());
        }
        var waiting = view("3456", "", "LEAD", 4);
        input.inspect(false);
        assertTrue(input.canInspect(waiting));
        assertFalse(input.selectable(waiting));
        input.inspect(true);
        assertTrue(input.inspecting());
        assertTrue(input.pointer(waiting));
        input.startDrag(waiting, 1);
        input.drag(waiting, 3);
        input.inspect(false);
        assertFalse(input.dragging(1));
        assertFalse(input.pointer(waiting));
        assertEquals(cards("345"), input.selected());
        assertFalse(input.canPlay(waiting));
        input.openMenu();
        assertTrue(input.pointer(waiting));
        assertFalse(input.canInspect(waiting));
        input.closeMenu();
        assertFalse(input.pointer(waiting));
    }

    @Test
    public void waitingSelectionSurvivesNewTargetButCannotPlayUntilValidatedAgainstIt() {
        var waiting = view("45678", "34567", "FOLLOW", 3);
        input.inspect(true);
        drag(waiting, 0, 4);
        input.inspect(false);
        var pause = view("45678", "56789", "PLAY_PAUSE", 4);
        input.sync(waiting, pause, false);
        assertFalse(input.pointer(pause));
        var active = follow("45678", "56789");
        input.sync(pause, active, false);
        assertTrue(input.pointer(active));
        assertEquals(waiting.hand(), input.selected());
        assertFalse(input.canPlay(active));
        assertTrue(input.canPlay(follow("45678", "34567")));
        input.sync(active, view("45678", "56789", "PLAY_PAUSE", 7), false);
        assertTrue(input.selected().isEmpty());
    }

    @Test
    public void presenceChangeRenewsWindowWithoutBreakingDragOrItsUndoState() {
        var active = follow("455678", "34567");
        var refreshed = new DoudizhuView(active.board(), active.self(), active.hand(), active.actions(),
                active.window() + 1, active.revision() + 1, false, true, true, List.of(), Optional.empty());
        input.toggle(active, active.hand().get(3));
        input.startDrag(active, 0);
        input.drag(active, 4);
        input.sync(active, refreshed, false);
        assertTrue(input.dragging(4));
        assertEquals(5, input.selected().size());
        input.cancelDrag();
        assertEquals(List.of(active.hand().get(3)), input.selected());
    }

    @Test
    public void changingTurnMidDragCannotApplyAssistanceOrSubmitAnOldGesture() {
        var waiting = view("455678", "34567", "FOLLOW", 3);
        input.inspect(true);
        input.startDrag(waiting, 0);
        input.drag(waiting, 5);
        var active = follow("455678", "34567");
        input.sync(waiting, active, false);
        input.inspect(false);
        input.releaseDrag(active);
        assertEquals(active.hand(), input.selected());
        assertFalse(input.canPlay(active));
        input.startDrag(active, 2);
        input.sync(active, null, false);
        input.releaseDrag(active);
        assertTrue(input.selected().isEmpty());
        assertFalse(input.inspecting());
    }
}
