package dev.gameplat.engine.control;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import static org.junit.Assert.*;

public class SeatControlsTest {
    private static final UUID TABLE = new UUID(1, 0), ROUND = new UUID(2, 0);
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2);
    private UUID player = A;
    private long number = 7, elapsed = 3000, remaining = 27000;
    private boolean paused;
    private int projections;
    private ThinkTime delay = ThinkTime.NORMAL;
    private final List<String> attempts = new ArrayList<>();
    private final SeatControls<String, String> controls = new SeatControls<>(TABLE, ROUND, new SeatControls.Port<>() {
        @Override
        public Optional<UUID> participant(int seat) {
            return seat == 42 ? Optional.of(player) : Optional.empty();
        }

        @Override
        public Optional<TurnWindow> window(int seat, UUID participant) {
            return paused ? Optional.empty() : Optional.of(new TurnWindow(number, elapsed, remaining, delay));
        }

        @Override
        public Optional<String> input(int seat, UUID participant) {
            projections++;
            return Optional.of("own");
        }

        @Override
        public boolean submit(int seat, UUID participant, long window, String intent) {
            assertEquals(42, seat);
            assertEquals(player, participant);
            assertEquals(number, window);
            attempts.add(intent);
            return intent.equals("own");
        }
    });

    private void assign(Function<String, String> strategy) {
        assertTrue(controls.assign(42, SeatControl.computer(A), strategy));
    }

    private boolean step() {
        return controls.tick(TABLE, ROUND);
    }

    @Test
    public void logicalSeatDriverAndOptionalEntityAreIndependent() {
        assertTrue(controls.current(0).isEmpty());
        assertTrue(controls.allowsPlayer(42, A));
        assertFalse(controls.assign(1, SeatControl.computer(A), s -> s));
        assertFalse(controls.assign(42, SeatControl.player(A), s -> s));
        assertFalse(controls.assign(42, SeatControl.computer(B), s -> s));
        assign(s -> s);
        assertFalse(controls.allowsPlayer(42, A));
        assertTrue(controls.current(42).orElseThrow().entityId().isEmpty());
        var withEntity = new SeatControl(A, SeatControl.Driver.COMPUTER, Optional.of(B));
        assertTrue(controls.assign(42, withEntity, s -> s));
        assertEquals(withEntity, controls.current(42).orElseThrow());
        assertFalse(controls.allowsPlayer(42, B));
        controls.revoke(42);
        assertTrue(controls.allowsPlayer(42, A));
    }

    @Test
    public void wrongTableOrRoundAndDuplicateTicksNeverRunTheDecisionTwice() {
        assign(input -> {
            assertFalse(step());
            return input;
        });
        assertFalse(controls.tick(B, ROUND));
        assertFalse(controls.tick(TABLE, A));
        assertTrue(step());
        assertFalse(step());
        assertEquals(List.of("own"), attempts);
    }

    @Test
    public void onlyTimeAlreadySpentInThisWindowCounts() {
        elapsed = 1999;
        delay = ThinkTime.QUICK;
        assign(s -> s);
        assertFalse(step());
        elapsed++;
        assertTrue(step());
        number++;
        delay = ThinkTime.NORMAL;
        elapsed = 2999;
        assertFalse(step());
        elapsed++;
        assertTrue(step());
        number++;
        elapsed = 4800;
        assign(s -> s);
        assertTrue(step());
        assertEquals(3, attempts.size());
        assertEquals(3, projections);
    }

    @Test
    public void shortenedWindowActsImmediatelyButZeroRemainingBelongsToTimeout() {
        elapsed = 800;
        remaining = 1100;
        assign(s -> s);
        assertTrue(step());
        number++;
        remaining = 0;
        assign(s -> { throw new AssertionError("expired"); });
        assertFalse(step());
        assertEquals(1, attempts.size());
    }

    @Test
    public void rejectChangesDuringComputationEvenIfSameParticipantReturns() {
        assign(s -> { number++; return s; });
        assertFalse(step());
        assign(s -> { remaining = 0; return s; });
        assertFalse(step());
        remaining = 2000;
        assign(s -> { paused = true; return s; });
        assertFalse(step());
        paused = false;
        assign(s -> { player = B; return s; });
        assertFalse(step());
        assertTrue(controls.allowsPlayer(42, B));
        player = A;
        assign(s -> {
            controls.revoke(42);
            assign(input -> input);
            return "old";
        });
        assertFalse(step());
        assertTrue(step());
        assertEquals(List.of("own"), attempts);
    }

    @Test
    public void rejectedIntentDoesNotLoopEveryTick() {
        assign(s -> "illegal");
        assertFalse(step());
        assertFalse(step());
        number++;
        assertFalse(step());
        assertEquals(List.of("illegal", "illegal"), attempts);
    }

    @Test
    public void missingChairDoesNotConsumeTheAttemptAndOnlyOwnerCanReturnAtFinish() {
        assign(s -> s);
        assertFalse(controls.tick(TABLE, ROUND, seat -> false));
        assertEquals(0, projections);
        assertTrue(step());
        controls.close();
        controls.returnToPlayer(42, B);
        assertFalse(controls.allowsPlayer(42, A));
        controls.returnToPlayer(42, A);
        assertTrue(controls.allowsPlayer(42, A));
        assertTrue(controls.closed());
        assertFalse(step());
        assertEquals(List.of("own"), attempts);
    }

    @Test
    public void closedRoundDiscardsDecisionAndKeepsFinalViewPrivate() {
        assign(s -> { controls.close(); return s; });
        assertFalse(step());
        controls.close();
        controls.revoke(42);
        assertFalse(controls.allowsPlayer(42, A));
        assertFalse(controls.assign(42, SeatControl.computer(A), s -> s));
        assertFalse(step());
        assertTrue(attempts.isEmpty());
    }
}
