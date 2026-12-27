package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.client.ui.TableHud;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.doudizhu.cards.PokerCard.fromId;
import static org.junit.Assert.*;

public class TopCardsTest {
    private static final List<PokerCard> BOTTOM = List.of(fromId("hearts_6"), fromId("clubs_8"), fromId("clubs_3"));
    private static final List<PokerCard> PAIR = List.of(fromId("hearts_9"), fromId("clubs_9"));
    private static final Seat IDLE = seat(0, 17, List.of(), false);
    private static final Seat LEADER = seat(1, 18, PAIR, false);

    private static Seat seat(int id, int count, List<PokerCard> cards, boolean passed) {
        return new Seat(id, id, "Player" + id, count, false, false, 1, "", cards, passed, "SEATED");
    }

    private static DoudizhuBoard board(String phase, List<PokerCard> target, Seat... seats) {
        return new DoudizhuBoard(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(1, 1), new UUID(1, 2), phase, false, 5, 1, -1, 1, 0, BOTTOM, target, List.of(seats));
    }

    @Test
    public void bottomAppearsOnlyFromRevealUntilFirstPlayIncludingOnJoin() {
        var lord = seat(1, 20, List.of(), false);
        var farmer = seat(2, 17, List.of(), false);
        for (String phase : List.of("DEAL", "CALL", "ROB", "SHOW_BID", "REDEAL", "LANDLORD", "SETTLED")) {
            var board = board(phase, List.of(), IDLE, lord, farmer);
            assertTrue(phase, PokerTabletop.hudCards(board, Optional.empty()).isEmpty());
        }
        for (String phase : List.of("REVEAL", "DOUBLE", "SHOW_DOUBLES", "LEAD")) {
            var board = board(phase, List.of(), IDLE, lord, farmer);
            assertEquals(phase, BOTTOM, PokerTabletop.hudCards(board, Optional.empty()));
        }
        var first = board("PLAY_PAUSE", PAIR, IDLE, LEADER, farmer);
        var previous = new PokerTabletop(null, board("LEAD", List.of(), IDLE, lord, farmer), 0);
        var expected = PAIR.stream().sorted(PokerCard.HAND_ORDER).toList();
        assertEquals(expected, PokerTabletop.hudCards(first, Optional.of(previous)));
        var follow = board("FOLLOW", PAIR, IDLE, LEADER, farmer);
        assertEquals(expected, PokerTabletop.hudCards(follow, Optional.empty()));
    }

    @Test
    public void aPassKeepsThePlayUntilTheNextLeadAndNeverBringsBackBottom() {
        var pass = seat(2, 17, List.of(), true);
        var firstPass = board("PLAY_PAUSE", PAIR, IDLE, LEADER, pass);
        var scene = new PokerTabletop(null, firstPass, 0);
        var cards = scene.center().orElseThrow().cards();
        assertEquals(cards, PokerTabletop.hudCards(firstPass, Optional.of(scene)));
        var bothPassed = board("PLAY_PAUSE", List.of(), seat(0, 17, List.of(), true), LEADER, pass);
        assertEquals(cards, PokerTabletop.hudCards(bothPassed, Optional.empty()));
        var next = board("LEAD", List.of(), IDLE, seat(1, 18, List.of(), false), seat(2, 17, List.of(), false));
        assertTrue(PokerTabletop.hudCards(next, Optional.of(scene)).isEmpty());
    }

    @Test
    public void laterPlayOverridesStaleSamePhaseAndFinishDoesNotRequireTarget() {
        var farmer = seat(2, 17, List.of(), false);
        var old = new PokerTabletop(null, board("PLAY_PAUSE", PAIR, IDLE, LEADER, farmer), 0);
        var rocket = List.of(fromId("big_joker"), fromId("small_joker"));
        var next = board("PLAY_PAUSE", List.of(), IDLE, LEADER, seat(2, 15, rocket, false));
        assertEquals(rocket, PokerTabletop.hudCards(next, Optional.of(old)));
        var finish = board("FINISH", List.of(), IDLE, LEADER, seat(2, 0, rocket, false));
        assertEquals(rocket, PokerTabletop.hudCards(finish, Optional.empty()));
        assertTrue(PokerTabletop.hudCards(board("DEAL", List.of(), IDLE, LEADER, farmer), Optional.of(old)).isEmpty());
    }

    @Test
    public void topIsStableAndBothCornersStayReadableAcrossLayouts() {
        int top = 5;
        for (var layout : List.of(new MatchLayout(320, 240), new MatchLayout(427, 240),
                new MatchLayout(480, 360), new MatchLayout(640, 480), new MatchLayout(1920, 1080))) {
            int width = layout.width(), height = layout.height();
            var ring = RingLayout.arrange(List.of(0, 1, 2), true, RingLayout.Order.COUNTERCLOCKWISE, width, height);
            var waiting = MatchLayout.waiting(width, height, 32);
            for (boolean icon : List.of(true, false)) {
                for (int count = 1; count <= 20; count++) {
                    MatchLayout.Box last = null;
                    for (int i = 0; i < count; i++) {
                        var box = layout.topCard(count, i, ring, icon);
                        assertEquals(box, waiting.topCard(count, i, ring, icon));
                        assertEquals(box.w() * 3, box.h() * 2);
                        assertTrue(box.y() >= top && box.y() + box.h() < layout.phaseY());
                        assertTrue(box.y() + box.h() < MatchLayout.waiting(width, height, height).handTop());
                        assertTrue(box.x() >= ring.right());
                        assertTrue(box.x() + box.w() < MatchLayout.gear(width, icon).x());
                        if (count <= 3) {
                            assertEquals(TableHud.cardWidth(width, height), box.w());
                            assertEquals(top, box.y());
                        }
                        if (last != null && box.y() == last.y()) {
                            assertTrue(box.x() - last.x() >= 12);
                            if (count <= 3) assertTrue(box.x() >= last.x() + last.w());
                        } else if (last != null) {
                            assertTrue(box.y() - last.y() >= 24);
                        }
                        last = box;
                    }
                }
            }
        }
    }
}
