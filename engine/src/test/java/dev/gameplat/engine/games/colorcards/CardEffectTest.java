package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.CardEffect.*;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.REJECTED;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class CardEffectTest {
    private final RoundFixture.Time time = new RoundFixture.Time();
    private final List<PublicAction.Event> events = new ArrayList<>();

    @Test
    public void fourSeatsStackReflectPassAndBlockInOrder() {
        // 椅位顺序 A、B、D、C 与逻辑席位编号不同。
        var round = time.start(List.of(A, B, C, D), List.of("red/draw_two/1", "none/wild_draw_four/1",
                "green/reverse/1", "none/shield/1", "blue/draw_two/1", "green/skip/1", "red/reverse/1"));
        expect(round, A, "red/draw_two/1", new PenaltySent(A.seatId(), B.seatId(), DRAW_TWO, 2));
        expect(round, B, "none/wild_draw_four/1");
        events.clear();
        round.collect(events, () -> round.chooseColor(B.playerId(), round.current().orElseThrow(), GREEN));
        assertEquals(List.of(new ColorChosen(B.seatId(), GREEN),
                new PenaltySent(B.seatId(), D.seatId(), WILD_DRAW_FOUR, 6)), events);

        events.clear();
        assertEquals(REJECTED, round.collect(events, () -> time.play(round, D, "red/reverse/1")));
        assertTrue(events.isEmpty());
        expect(round, D, "green/reverse/1", new Reversed(D.seatId(), B.seatId(), false, true),
                new PenaltySent(D.seatId(), B.seatId(), REVERSE, 6));
        expect(round, B, "green/skip/1", new PenaltySent(B.seatId(), A.seatId(), SKIP, 6));
        expect(round, A, "blue/draw_two/1", new PenaltySent(A.seatId(), C.seatId(), DRAW_TWO, 8));
        expect(round, C, "none/shield/1", new Shielded(C.seatId(), ShieldUse.ORDINARY));
        assertEquals(0, round.penaltyAmount());
    }

    @Test
    public void onlyFirstActiveReverseGrantsPlayableBonus() {
        var round = time.start(List.of(A, B), List.of("red/reverse/1", "red/3/1", "red/reverse/2"));
        expect(round, A, "red/reverse/1", new Reversed(A.seatId(), B.seatId(), false, false),
                new BonusGranted(A.seatId()));
        expect(round, A, "red/reverse/2", new Reversed(A.seatId(), B.seatId(), true, false));

        var defense = time.start(List.of(A, B), List.of("red/draw_two/1", "red/reverse/1"));
        time.play(defense, A, "red/draw_two/1");
        expect(defense, B, "red/reverse/1", new Reversed(B.seatId(), A.seatId(), false, true),
                new PenaltySent(B.seatId(), A.seatId(), REVERSE, 2), new PenaltyAccepted(A.seatId(), 2));
    }

    @Test
    public void activeSkipTargetsAdjacentSeatAfterReverse() {
        var round = time.start(List.of(D, C, B, A), List.of("red/reverse/1", "red/1/1", "red/2/1", "red/skip/1"));
        expect(round, A, "red/reverse/1", new Reversed(A.seatId(), C.seatId(), false, false));
        expect(round, C, "red/skip/1", new Skipped(C.seatId(), D.seatId()));
        time.finish(round);
        assertEquals(B.seatId(), round.turn().seat());
    }

    @Test
    public void shieldAgainstLightningPrecedesDeferredSkip() {
        var round = time.scripted(List.of(A, B, C), List.of("none/lightning/1", "red/skip/1",
                "none/shield/1"), "red/9/1", List.of(BLUE, RED));
        time.play(round, A, "none/lightning/1");
        expect(round, B, "red/skip/1");
        expect(round, C, "none/shield/1", new Shielded(C.seatId(), ShieldUse.LIGHTNING),
                new Skipped(B.seatId(), C.seatId()));

        var active = time.start(List.of(A, B), List.of("none/shield/1"));
        expect(active, A, "none/shield/1", new Shielded(A.seatId(), ShieldUse.ACTIVE));
    }

    private void expect(ColorCardsRound round, Member actor, String card, CardEffect... expected) {
        events.clear();
        assertNotEquals(REJECTED, round.collect(events, () -> time.play(round, actor, card)));
        assertTrue(events.get(0) instanceof PublicAction.Played);
        assertEquals(List.of(expected), events.stream().filter(CardEffect.class::isInstance).toList());
    }
}
