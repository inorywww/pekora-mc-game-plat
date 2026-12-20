package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static org.junit.Assert.*;

public class RingPreviewTest {
    private static Card card(String id) {
        return StandardDeck.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }

    private static ColorCardsSnapshot view(boolean clockwise, List<Integer> ids, int seat, String id) {
        var round = new UUID(5, 24);
        var hand = List.of(card(id), card("green/8/1"));
        var decision = new Decision(new Token(round, 4, seat), Set.of(Action.PLAY), List.of(hand.get(0)), true, List.of());
        var table = new Table(card("red/3/1"), new TableColors(RED, RED), 80, seat, clockwise, 0, 0, false,
                20000, false, new PublicTimer(4, 30000));
        var entries = ids.stream().map(i -> new SeatEntry(i, new UUID(0, i), "P" + i, 2)).toList();
        return new ColorCardsSnapshot(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(5, 3), round, entries, Optional.of(table),
                Optional.of(new Personal(seat, hand, Optional.of(decision))), Optional.empty(), 0, Optional.empty());
    }

    @Test
    public void targetsFollowActualChairsInBothDirections() {
        for (var ids : List.of(List.of(8, 3), List.of(6, 8, 3), List.of(6, 8, 3, 7))) {
            for (boolean clockwise : List.of(true, false)) {
                for (String id : List.of("red/reverse/1", "red/skip/1", "red/draw_two/1",
                        "none/wild_draw_four/1", "none/lightning/1")) {
                    var snap = view(clockwise, ids, 8, id);
                    var selection = new HandSelection();
                    assertTrue(selection.toggle(snap, card(id)));
                    var seats = RingSeats.from(snap);
                    var p = RingPreview.from(snap, seats, selection.evaluate(snap)).orElseThrow();
                    boolean forward = clockwise != id.contains("reverse");
                    assertEquals(forward, p.clockwise());
                    int next = Math.floorMod(ids.indexOf(8) + (forward ? 1 : -1), ids.size());
                    assertEquals(ids.get(next).intValue(), seats.clockwise().get(p.targetIndex()).seat());
                    assertEquals(id.contains("four") ? 4 : id.contains("two") ? 2 : 0, p.amount());
                    assertEquals(clockwise, snap.table().orElseThrow().clockwise());
                    assertTrue(selection.toggle(snap, card(id)));
                    assertTrue(RingPreview.from(snap, seats, selection.evaluate(snap)).isEmpty());
                }
            }
        }
    }

    @Test
    public void lastAttackDoesNotPreviewAnEffect() {
        var snap = view(true, List.of(8, 3), 8, "red/draw_two/1");
        var me = snap.personal().orElseThrow();
        var one = new Personal(me.seat(), me.hand().subList(0, 1), me.decision());
        var v = new ColorCardsSnapshot(snap.dimension(), snap.center(), snap.tableId(), snap.roundId(),
                snap.seats(), snap.table(), Optional.of(one), Optional.empty(), 0, Optional.empty());
        var selection = new HandSelection();
        assertTrue(selection.toggle(v, one.hand().get(0)));
        assertTrue(RingPreview.from(v, RingSeats.from(v), selection.evaluate(v)).isEmpty());
    }

    @Test
    public void noEffectForShieldOrOtherViewersAndSelectionClearsOnSeatChange() {
        var ids = List.of(8, 3, 6);
        var v = view(true, ids, 8, "none/shield/1");
        var selection = new HandSelection();
        selection.toggle(v, card("none/shield/1"));
        assertTrue(RingPreview.from(v, RingSeats.from(v), selection.evaluate(v)).isEmpty());
        var other = view(true, ids, 3, "red/skip/1");
        assertTrue(selection.evaluate(other).selected().isEmpty());
        selection.toggle(other, card("red/skip/1"));
        var publicView = new ColorCardsSnapshot(v.dimension(), v.center(), v.tableId(), v.roundId(),
                other.seats(), other.table(), Optional.empty(), Optional.empty(), 0, Optional.empty());
        assertTrue(RingPreview.from(publicView, RingSeats.from(publicView), selection.evaluate(other)).isEmpty());
    }
}
