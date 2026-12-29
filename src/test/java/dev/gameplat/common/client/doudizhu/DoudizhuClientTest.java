package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.Management;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.Settlement;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static org.junit.Assert.*;

public class DoudizhuClientTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final ResourceLocation OTHER = ResourceLocation.tryParse("minecraft:the_end");
    private static final List<PokerCard> HAND = PokerCard.deck().stream()
            .filter(card -> !card.id().equals("hearts_5")).limit(20).toList();

    private static DoudizhuBoard board(ResourceLocation dimension, String phase) {
        return new DoudizhuBoard(dimension, BlockPos.ZERO, new UUID(0, 1), new UUID(0, 2),
                phase, phase.equals("PAUSED"), 8, 0, 0, 1, 0, List.of(),
                List.of(PokerCard.fromId("hearts_5")), List.of());
    }

    static DoudizhuView view(String phase, int self, long window, long revision, Action... actions) {
        return new DoudizhuView(board(WORLD, phase), self, self < 0 ? List.of() : HAND, Set.of(actions),
                window, revision, phase.equals("PAUSED"), self >= 0, true, self < 0 ? List.of(2) : List.of(),
                phase.equals("SETTLED") ? Optional.of(new DoudizhuView.Result(
                        Map.of(0, 2, 1, -1, 2, -1), 1, false, Settlement.Spring.NONE)) : Optional.empty());
    }

    static DoudizhuView follow(int seconds, long window, String presence, Action... actions) {
        var base = board(WORLD, "FOLLOW");
        var self = new DoudizhuBoard.Seat(0, 0, "A", HAND.size(), true, false,
                1, "", List.of(), false, presence);
        var board = new DoudizhuBoard(WORLD, BlockPos.ZERO, base.tableId(), base.roundId(), base.phase(),
                false, seconds, 0, 0, 1, 0, List.of(), base.target(), List.of(self));
        return new DoudizhuView(board, 0, HAND, Set.of(actions), window, 2,
                false, true, true, List.of(), Optional.empty());
    }

    @Test
    public void countdownRefreshKeepsTheDrawnButtonButCannotAuthorizeANewDecision() {
        var input = new MatchInput();
        var auto = follow(40, 5, "SEATED", PASS);
        var refreshed = follow(39, 5, "SEATED", PASS);
        assertNotEquals(auto, refreshed);
        assertTrue(input.acceptsClick(auto, refreshed));
        assertTrue(input.acceptsClick(follow(40, 5, "SEATED", PLAY, PASS), follow(39, 5, "SEATED", PLAY, PASS)));
        assertFalse(input.acceptsClick(auto, follow(39, 6, "SEATED", PASS)));
        assertFalse(input.acceptsClick(auto, follow(39, 5, "SEATED", PLAY, PASS)));
        assertFalse(input.acceptsClick(auto, follow(39, 5, "AWAY", PASS)));
        assertFalse(input.acceptsClick(auto, follow(0, 5, "SEATED", PASS)));
        assertFalse(input.acceptsClick(auto, view("LEAD", 0, 5, 2, PLAY)));
        var changedPermissions = new DoudizhuView(refreshed.board(), 0, HAND, Set.of(PASS), 5, 3,
                false, true, true, List.of(), Optional.empty());
        assertFalse(input.acceptsClick(auto, changedPermissions));
        input.openMenu();
        assertFalse(input.acceptsClick(auto, refreshed));
        assertTrue(input.acceptsClick(auto, auto));
        input.closeMenu();
        input.sync(null, auto, false);
        input.back(auto);
        assertFalse(input.acceptsClick(auto, refreshed));
    }

    @Test
    public void heldButtonAllowsCountdownButNotAnotherDecisionOrSelection() {
        var input = new MatchInput();
        var turn = follow(40, 5, "SEATED", PLAY, PASS);
        input.toggle(turn, HAND.get(0));
        var press = input.press(turn);
        assertTrue(input.acceptsRelease(press, turn));
        assertTrue(input.acceptsRelease(press, follow(39, 5, "SEATED", PLAY, PASS)));
        assertFalse(input.acceptsRelease(press, follow(0, 5, "SEATED", PLAY, PASS)));
        assertFalse(input.acceptsRelease(press, follow(39, 6, "SEATED", PLAY, PASS)));
        assertFalse(input.acceptsRelease(press, follow(39, 5, "SEATED", PASS)));
        assertFalse(input.acceptsRelease(press, follow(39, 5, "AWAY", PLAY, PASS)));
        input.toggle(turn, HAND.get(1));
        assertFalse(input.acceptsRelease(press, turn));
    }

    @Test
    public void heldMenuAndReturnRequireOriginalAuthorizationAndDialog() {
        var input = new MatchInput();
        var view = view("LEAD", -1, 0, 3);
        input.openMenu();
        var menu = input.press(view);
        input.confirm(Management.TAKE_OVER, 2);
        assertFalse(input.acceptsRelease(menu, view));
        var confirm = input.press(view);
        assertTrue(input.acceptsRelease(confirm, view));
        assertFalse(input.acceptsRelease(confirm, view("LEAD", -1, 0, 4)));
        input.confirm(Management.CLEAR, -1);
        assertFalse(input.acceptsRelease(confirm, view));
        input.closeMenu();
        assertFalse(input.acceptsRelease(menu, view));
        var score = view("SETTLED", 0, 0, 5);
        var close = input.press(score);
        assertTrue(input.acceptsRelease(close, score));
        assertFalse(input.acceptsRelease(close, view("LEAD", 0, 1, 5, PLAY)));
    }

    @After
    public void reset() {
        DoudizhuClient.disconnect();
    }

    @Test
    public void publicBoardNeverOpensPersonalViewAndWorldChangesDropPrivateState() {
        for (var dimension : List.of(WORLD, OTHER)) {
            var board = board(dimension, "FOLLOW");
            DoudizhuClient.acceptTable(new DoudizhuTableUpdate(dimension, BlockPos.ZERO, Optional.of(board)));
            assertEquals(board, DoudizhuClient.board(dimension, BlockPos.ZERO).orElseThrow());
            assertTrue(DoudizhuClient.current().isEmpty());
        }
        var view = view("FOLLOW", 2, 1, 2, PLAY, PASS);
        DoudizhuClient.accept(new DoudizhuUpdate(Optional.of(view), false));
        DoudizhuClient.INPUT.toggle(view, HAND.get(4));
        assertEquals(view, DoudizhuClient.current().orElseThrow());
        DoudizhuClient.unload(WORLD);
        assertTrue(DoudizhuClient.INPUT.selected().isEmpty());
        assertTrue(DoudizhuClient.current().isEmpty());
        assertTrue(DoudizhuClient.board(WORLD, BlockPos.ZERO).isEmpty());
        assertTrue(DoudizhuClient.board(OTHER, BlockPos.ZERO).isPresent());
        DoudizhuClient.acceptTable(new DoudizhuTableUpdate(OTHER, BlockPos.ZERO, Optional.empty()));
        assertTrue(DoudizhuClient.board(OTHER, BlockPos.ZERO).isEmpty());
    }

    @Test
    public void waitingAndAutomaticPassLeaveInputFreeUntilManualManagement() {
        var input = new MatchInput();
        var waiting = view("PLAY_PAUSE", 0, 11, 1);
        input.sync(null, waiting, false);
        assertFalse(input.pointer(waiting));
        input.toggle(waiting, HAND.get(0));
        assertTrue(input.selected().isEmpty());
        input.sync(waiting, waiting, true);
        assertFalse(input.menu());
        assertFalse(input.pointer(waiting));
        input.inspect(true);
        assertTrue(input.pointer(waiting));
        input.openMenu();
        input.inspect(false);
        assertTrue(input.menu());
        assertTrue(input.pointer(waiting));
        input.confirm(Management.CLEAR, -1);
        input.sync(waiting, waiting, false);
        assertNotNull(input.confirmation());
        input.cancel();
        assertTrue(input.menu());
        input.closeMenu();
        assertFalse(input.pointer(waiting));
        assertTrue(input.pointer(view("PAUSED", 2, 1, 1)));
        assertTrue(input.pointer(view("SETTLED", 2, 1, 1)));
    }

    @Test
    public void takeoverNeverReusesAnEarlierConfirmationOrSelection() {
        var input = new MatchInput();
        var before = view("LEAD", 0, 12, 2, PLAY);
        input.toggle(before, HAND.get(1));
        var candidate = view("LEAD", -1, 0, 3);
        input.sync(before, candidate, true);
        assertTrue(input.selected().isEmpty());
        assertTrue(input.menu());
        input.confirm(Management.TAKE_OVER, 2);
        var changed = view("LEAD", -1, 0, 4);
        input.sync(candidate, changed, false);
        assertNull(input.confirmation());
        input.confirm(Management.TAKE_OVER, 2);
        var after = view("LEAD", 2, 13, 5, PLAY);
        input.sync(changed, after, false);
        assertNull(input.confirmation());
        assertFalse(input.menu());
        assertTrue(input.selected().isEmpty());
        input.openMenu();
        input.confirm(Management.YIELD, -1);
        input.sync(after, null, false);
        assertNull(input.confirmation());
        assertFalse(input.menu());
    }

    @Test
    public void followValidatesOnlyTheChosenCardsAndResetsWhenTurnEnds() {
        var input = new MatchInput();
        var view = view("FOLLOW", 1, 23, 2, PLAY, PASS);
        assertTrue(input.pointer(view));
        assertFalse(input.canPlay(view));
        var low = PokerCard.fromId("spades_3");
        var high = PokerCard.fromId("clubs_6");
        input.toggle(view, low);
        assertFalse(input.canPlay(view));
        input.toggle(view, low);
        input.toggle(view, high);
        assertTrue(input.canPlay(view));
        input.sync(view, view, false);
        assertEquals(List.of(high), input.selected());
        input.toggle(view, PokerCard.fromId("hearts_2"));
        assertEquals(List.of(high), input.selected());
        input.clear();
        assertFalse(input.canPlay(view));
        input.toggle(view, high);
        var refreshed = view("FOLLOW", 1, 24, 3, PLAY, PASS);
        input.sync(view, refreshed, false);
        assertEquals(List.of(high), input.selected());
        assertTrue(input.canPlay(refreshed));
        input.sync(refreshed, view("PLAY_PAUSE", 1, 25, 3), false);
        assertTrue(input.selected().isEmpty());
        var lead = view("LEAD", 0, 25, 2, PLAY);
        input.toggle(lead, low);
        assertTrue(input.canPlay(lead));
    }

    @Test
    public void automaticPassKeepsThePublicFollowClockAndOnlyShortensThePersonalBar() {
        for (int elapsed = 0; elapsed <= 3; elapsed++) {
            var auto = follow(40 - elapsed, 3, "SEATED", PASS);
            assertTrue(auto.automaticPass());
            assertEquals(List.of(PASS), MatchInput.choices(auto));
            assertTrue(new MatchInput().pointer(auto));
            assertEquals(40, SeatDisplay.limitSeconds(auto.board(), HAND.size()));
            assertEquals(3, MatchHud.limitSeconds(auto));
            assertEquals(3 - elapsed, MatchHud.remainingSeconds(auto));
            var choice = follow(40 - elapsed, 3, "SEATED", PASS, PLAY);
            assertEquals(40, MatchHud.limitSeconds(choice));
            assertEquals(auto.board(), choice.board());
            assertEquals(choice.board().seconds(), MatchHud.remainingSeconds(choice));
            assertFalse(choice.automaticPass());
        }
        assertFalse(follow(40, 0, "SEATED", PASS).automaticPass());
        assertFalse(follow(40, 1, "SEATED").automaticPass());
        assertFalse(follow(40, 1, "OFFLINE", PASS).automaticPass());
        assertFalse(follow(40, 1, "AWAY", PASS).automaticPass());
        assertFalse(view("FOLLOW", 0, 1, 2).automaticPass());
    }

    @Test
    public void reconnectDoesNotRoundTheLastFractionOfASecondBackUp() {
        var pass = follow(38, 30, "SEATED", PASS);
        long before = net.minecraft.Util.getMillis();
        DoudizhuClient.accept(DoudizhuUpdate.sample(pass, true, 37_163));
        long after = net.minecraft.Util.getMillis();
        long now = DoudizhuClient.secondStartedAt() + 837;
        assertTrue(now >= before && now <= after);
        var timer = MatchHud.personalBar(pass, DoudizhuClient.secondStartedAt(), now).orElseThrow();
        assertEquals(163, timer.remainingMillis());
        assertEquals(0, MatchHud.personalBar(pass, DoudizhuClient.secondStartedAt(), now + 163)
                .orElseThrow().remainingMillis());
    }

    @Test
    public void smoothPersonalTimerKeepsItsTypeAcrossFoldAndLastSeconds() {
        var auto = follow(39, 3, "SEATED", PASS);
        var bar = MatchHud.personalBar(auto, 600, 1012).orElseThrow();
        assertTrue(bar.automatic());
        assertEquals(1588, bar.remainingMillis());
        assertEquals(1588 / 3000f, bar.fraction(), .0001f);
        assertEquals(0, MatchHud.personalBar(auto, 600, 2601).orElseThrow().remainingMillis());
        for (var layout : List.of(new MatchLayout(320, 240), MatchLayout.waiting(320, 240, 59))) {
            int y = bar.top(layout.usableBottom(), layout.handTop());
            assertTrue(y + 4 < layout.hand(20, 0, true).y());
            if (!layout.waiting()) assertTrue(layout.action(1, 0).y() + 20 < y);
            for (var normal : List.of(follow(3, 3, "SEATED", PASS, PLAY),
                    view("DOUBLE", 0, 4, 1, DOUBLE, DECLINE_DOUBLE), view("LEAD", 0, 5, 1, PLAY))) {
                var regular = MatchHud.personalBar(normal, 1000, 1100).orElseThrow();
                assertFalse(regular.automatic());
                assertEquals(layout.usableBottom() - 6, regular.top(layout.usableBottom(), layout.handTop()));
            }
        }
        for (String phase : List.of("PLAY_PAUSE", "SETTLED", "PAUSED", "DOUBLE")) {
            assertTrue(MatchHud.personalBar(view(phase, 0, 11, 1), 1000, 1001).isEmpty());
        }
    }

    @Test
    public void onlyPassButtonUsesTheCenteredStandardActionBox() {
        var auto = follow(40, 3, "SEATED", PASS);
        var choices = MatchInput.choices(auto);
        for (var layout : List.of(new MatchLayout(320, 240), new MatchLayout(641, 410))) {
            var pass = layout.action(choices.size(), choices.indexOf(PASS));
            assertEquals(layout.action(1, 0), pass);
            assertEquals(layout.width() / 2, pass.x() + pass.w() / 2);
            assertTrue(pass.contains(layout.width() / 2, pass.y() + pass.h() / 2));
            assertFalse(pass.contains(pass.x() + pass.w(), pass.y()));
            assertTrue(pass.y() + pass.h() < layout.hand(HAND.size(), 0, true, true).y());
        }
    }

    @Test
    public void actionOrderAndCountdownFollowServerDecision() {
        for (var pair : Map.of("CALL", List.of(DECLINE_CALL, CALL), "ROB", List.of(DECLINE_ROB, ROB),
                "DOUBLE", List.of(DECLINE_DOUBLE, DOUBLE), "FOLLOW", List.of(PASS, PLAY),
                "LEAD", List.of(PLAY)).entrySet()) {
            var view = view(pair.getKey(), 0, 1, 1, pair.getValue().toArray(Action[]::new));
            assertTrue(new MatchInput().pointer(view));
            assertEquals(pair.getValue(), MatchInput.choices(view));
            assertEquals((int) Map.of("CALL", 18, "ROB", 16, "DOUBLE", 16, "LEAD", 60, "FOLLOW", 40)
                    .get(pair.getKey()), MatchHud.limitSeconds(view));
        }
        var lead = new DoudizhuView(board(WORLD, "LEAD"), 0, HAND.subList(1, 20), Set.of(PLAY),
                1, 1, false, true, true, List.of(), Optional.empty());
        assertEquals(45, MatchHud.limitSeconds(lead));
        assertTrue(MatchInput.choices(view("PLAY_PAUSE", 0, 2, 1)).isEmpty());
    }

    @Test
    public void fullHandFitsAndAllExposedEdgesAreClickable() {
        for (int width : List.of(320, 427, 640, 1920)) {
            var layout = new MatchLayout(width, 240);
            var input = new MatchInput();
            var view = view("LEAD", 0, 2, 1, PLAY);
            for (int i = 0; i < 20; i++) {
                var card = layout.hand(20, i, false);
                assertTrue(card.x() >= 0 && card.x() + card.w() <= width);
                assertEquals(HAND.get(i), layout.hit(HAND, input, card.x() + 12, card.y() + 5).orElseThrow());
                input.toggle(view, HAND.get(i));
                var up = layout.hand(20, i, true);
                assertEquals(HAND.get(i), layout.hit(HAND, input, up.x() + 3, up.y()).orElseThrow());
                assertTrue(up.y() > layout.action(1, 0).y() + 20);
            }
            assertTrue(layout.hit(HAND, input, width / 2, layout.action(1, 0).y()).isEmpty());
        }
    }

    @Test
    public void handScalesWithBothAxesAndHorizontalDragStopsAtTheEdges() {
        for (int width : List.of(320, 341, 342, 400, 496, 640, 1920)) {
            for (int height : List.of(240, 360, 480, 1080)) {
                var layout = new MatchLayout(width, height);
                assertEquals(-1, layout.dragIndex(0, 0));
                for (int count : List.of(1, 17, 20)) {
                    assertEquals(0, layout.dragIndex(count, -1));
                    assertEquals(count - 1, layout.dragIndex(count, width + 1));
                    for (int i = 0; i < count; i++) {
                        var card = layout.hand(count, i, false);
                        var raised = layout.hand(count, i, true);
                        assertEquals(3 * card.w(), 2 * card.h());
                        assertTrue(card.x() >= 8 && card.x() + card.w() <= width - 8);
                        assertEquals(i, layout.dragIndex(count, card.x()));
                        assertEquals(i, layout.dragIndex(count, card.x() + card.w() * .38));
                        assertEquals(card.y() - 8, raised.y());
                        assertTrue(raised.y() - 3 > layout.action(2, 0).y() + 20);
                        assertSelectionBelowCard(layout, raised, height - 8);
                    }
                }
            }
        }
    }

    @Test
    public void waitingShowsWholeHandAboveHotbarIncludingPreselection() {
        for (int width : List.of(320, 427, 569, 854, 1920)) {
            for (int height : List.of(240, 320, 480, 1080)) {
                var expanded = new MatchLayout(width, height);
                assertFalse(expanded.waiting());
                for (int hudHeight : List.of(0, 49, 59, 69)) {
                    var compact = MatchLayout.waiting(width, height, hudHeight);
                    assertTrue(compact.waiting());
                    assertEquals(compact.hand(20, 0, true).y(), compact.handTop());
                    assertEquals(height, expanded.usableBottom());
                    int bottom = height - Math.max(24, hudHeight) - 8;
                    assertEquals(bottom + 8, compact.usableBottom());
                    for (int count : List.of(1, 2, 17, 20)) {
                        for (int i = 0; i < count; i++) {
                            var card = compact.hand(count, i, false);
                            var raised = compact.hand(count, i, true);
                            assertEquals(bottom, card.y() + card.h());
                            assertEquals(3 * card.w(), 2 * card.h());
                            assertTrue(card.w() < expanded.hand(count, i, false).w());
                            assertTrue(card.x() >= 8 && card.x() + card.w() <= width - 8);
                            assertEquals(new MatchLayout.Box(card.x(), card.y() - 3, card.w(), card.h()), raised);
                            assertTrue(raised.y() >= 0);
                            assertSelectionBelowCard(compact, raised, bottom);
                            if (i > 0) assertTrue(card.x() - compact.hand(count, i - 1, false).x() >= 14);
                        }
                    }
                }
            }
        }
    }

    private static void assertSelectionBelowCard(MatchLayout layout, MatchLayout.Box raised, int bottom) {
        var bar = layout.selectionBar(raised);
        assertEquals(raised.y() + raised.h(), bar.y());
        assertTrue(bar.h() > 0 && bar.y() + bar.h() <= bottom);
    }

    @Test
    public void tallStatusOverlayCannotPushWaitingHandOverSeatRing() {
        var layout = MatchLayout.waiting(320, 240, 200);
        assertTrue(layout.hand(20, 0, true).y() > 96);
    }
}
