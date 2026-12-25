package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.Management;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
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
    private static final List<PokerCard> HAND = PokerCard.deck().subList(0, 20);

    private static DoudizhuBoard board(ResourceLocation dimension, String phase) {
        return new DoudizhuBoard(dimension, BlockPos.ZERO, new UUID(0, 1), new UUID(0, 2),
                phase, phase.equals("PAUSED"), 8, 0, 0, 1, 0, List.of(),
                List.of(PokerCard.fromId("hearts_5")), List.of());
    }

    private static DoudizhuView view(String phase, int self, long window, long revision, Action... actions) {
        return new DoudizhuView(board(WORLD, phase), self, self < 0 ? List.of() : HAND, Set.of(actions),
                window, revision, phase.equals("PAUSED"), self >= 0, true, self < 0 ? List.of(2) : List.of(),
                phase.equals("SETTLED") ? Map.of(0, 2, 1, -1, 2, -1) : Map.of());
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
    public void followValidatesOnlyTheChosenCardsAndResetsOnNewWindow() {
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
        input.sync(view, view("FOLLOW", 1, 24, 2, PLAY, PASS), false);
        assertTrue(input.selected().isEmpty());
        var lead = view("LEAD", 0, 25, 2, PLAY);
        input.toggle(lead, low);
        assertTrue(input.canPlay(lead));
    }

    @Test
    public void actionOrderAndCountdownFollowServerDecision() {
        for (var pair : Map.of("CALL", List.of(DECLINE_CALL, CALL), "ROB", List.of(DECLINE_ROB, ROB),
                "DOUBLE", List.of(DECLINE_DOUBLE, DOUBLE), "FOLLOW", List.of(PASS, PLAY),
                "LEAD", List.of(PLAY)).entrySet()) {
            var view = view(pair.getKey(), 0, 1, 1, pair.getValue().toArray(Action[]::new));
            assertTrue(new MatchInput().pointer(view));
            assertEquals(pair.getValue(), MatchInput.choices(view));
            assertEquals((int) Map.of("CALL", 10, "ROB", 8, "DOUBLE", 8, "LEAD", 45, "FOLLOW", 25)
                    .get(pair.getKey()), MatchHud.limitSeconds(view));
        }
        assertTrue(MatchInput.choices(view("PLAY_PAUSE", 0, 2, 1)).isEmpty());
    }

    @Test
    public void fullHandAndLongTargetFitAndAllExposedEdgesAreClickable() {
        for (int width : List.of(320, 427, 640, 1920)) {
            var layout = new MatchLayout(width, 240);
            var input = new MatchInput();
            var view = view("LEAD", 0, 2, 1, PLAY);
            for (int i = 0; i < 20; i++) {
                var card = layout.hand(20, i, false, false);
                assertTrue(card.x() >= 0 && card.x() + card.w() <= width);
                assertEquals(HAND.get(i), layout.hit(HAND, input, card.x() + 12, card.y() + 5).orElseThrow());
                input.toggle(view, HAND.get(i));
                var up = layout.hand(20, i, true, false);
                assertEquals(HAND.get(i), layout.hit(HAND, input, up.x() + 3, up.y()).orElseThrow());
                assertTrue(up.y() > layout.action(3, 0).y() + 20);
                var target = layout.target(20, i);
                assertTrue(target.x() >= 0 && target.x() + target.w() <= width);
                assertTrue(target.y() + target.h() < layout.action(3, 0).y());
            }
            assertTrue(layout.hit(HAND, input, width / 2, layout.action(3, 1).y()).isEmpty());
        }
    }
}
