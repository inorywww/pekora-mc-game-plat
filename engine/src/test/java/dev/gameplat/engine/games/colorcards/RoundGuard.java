package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.games.colorcards.view.Settlement.Entry;
import dev.gameplat.engine.games.colorcards.view.Settlement.Outcome;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.LongSupplier;

import static org.junit.Assert.*;

/**
 * 验收测试守卫：每步校验 122 张牌归属唯一、合法动作可推进性与视图隔离，
 * 并在超过步数上限或墙钟时限时按异常中止，绝不自动判平。
 */
final class RoundGuard {
    static final class LimitExceededException extends AssertionError {
        enum Kind { STEP_LIMIT, WALL_TIMEOUT }

        private final Kind kind;
        private final int steps;

        LimitExceededException(Kind kind, int steps, String detail) {
            super(kind + " at step " + steps + ": " + detail);
            this.kind = kind;
            this.steps = steps;
        }

        Kind kind() {
            return kind;
        }

        int steps() {
            return steps;
        }
    }

    private static final UUID SPECTATOR = new UUID(0, 9999);
    private static final int HISTORY_TAIL = 20;

    private final UUID roundId;
    private final RoundSeats seats;
    private final ColorCardsRound round;
    private final int maxSteps;
    private final long maxWallNanos;
    private final LongSupplier wallNanos;
    private final long startedNanos;
    private final List<String> history = new ArrayList<>();
    private int steps;

    RoundGuard(UUID roundId, RoundSeats seats, ColorCardsRound round, int maxSteps, long maxWallMillis) {
        this(roundId, seats, round, maxSteps, maxWallMillis, System::nanoTime);
    }

    RoundGuard(UUID roundId, RoundSeats seats, ColorCardsRound round, int maxSteps,
               long maxWallMillis, LongSupplier wallNanos) {
        if (maxSteps <= 0 || maxWallMillis <= 0) {
            throw new IllegalArgumentException("Guard limits must be positive");
        }
        this.roundId = roundId;
        this.seats = seats;
        this.round = round;
        this.maxSteps = maxSteps;
        this.maxWallNanos = maxWallMillis * 1_000_000L;
        this.wallNanos = wallNanos;
        this.startedNanos = wallNanos.getAsLong();
    }

    boolean finished() {
        return round.winner().isPresent() || round.stalemate();
    }

    int steps() {
        return steps;
    }

    /** 记录一步操作并核验全牌归属、决策可推进性与步数/墙钟上限。 */
    void step(String note) {
        steps++;
        history.add(steps + ":" + note);
        verifyState();
        if (!finished()) {
            long elapsed = wallNanos.getAsLong() - startedNanos;
            if (elapsed > maxWallNanos) {
                throw new LimitExceededException(LimitExceededException.Kind.WALL_TIMEOUT, steps, diagnostics(elapsed));
            }
            if (steps >= maxSteps) {
                throw new LimitExceededException(LimitExceededException.Kind.STEP_LIMIT, steps, diagnostics(elapsed));
            }
        }
    }

    /** 校验当前局面不变量，不递增步数（可用于开局和终局复核）。 */
    void verifyState() {
        round.verifyOwnership();
        var watch = RoundViews.forPlayer(roundId, seats, round, SPECTATOR);
        assertTrue("Spectator must never receive private hand", watch.personal().isEmpty());

        if (finished()) {
            assertTrue("Finished round must close decision window", round.current().isEmpty());
            assertTrue("Finished round must hide table", watch.table().isEmpty());
            Settlement settlement = watch.settlement().orElseThrow();
            assertEquals(roundId, settlement.roundId());
            assertEquals(seats.clockwise().size(), settlement.entries().size());
            if (round.winner().isPresent()) {
                assertFalse("Winner and stalemate are mutually exclusive", round.stalemate());
                int winnerSeat = round.winner().orElseThrow();
                long wins = settlement.entries().stream().filter(e -> e.outcome() == Outcome.WIN).count();
                assertEquals(1, wins);
                for (Entry entry : settlement.entries()) {
                    if (entry.seat() == winnerSeat) {
                        assertEquals(Outcome.WIN, entry.outcome());
                        assertEquals(0, entry.remaining());
                    } else {
                        assertEquals(Outcome.LOSS, entry.outcome());
                        assertTrue("Loser must hold remaining cards", entry.remaining() > 0);
                    }
                }
            } else {
                for (Entry entry : settlement.entries()) {
                    assertEquals(Outcome.DRAW, entry.outcome());
                    assertTrue("Stalemate seat must hold remaining cards", entry.remaining() > 0);
                }
            }
            for (int seat : seats.clockwise()) {
                assertEquals(watch, RoundViews.forPlayer(roundId, seats, round, seats.player(seat)));
            }
            return;
        }

        var window = round.current().orElseThrow(() -> new AssertionError("Active round missing decision: " + diagnostics(0)));
        assertTrue("Active round must have no settlement", watch.settlement().isEmpty());
        var table = watch.table().orElseThrow();
        assertEquals(round.turn().seat(), window.seat());
        assertEquals(window.seat(), table.actingSeat());

        for (int seat : seats.clockwise()) {
            var view = RoundViews.forPlayer(roundId, seats, round, seats.player(seat));
            assertEquals(table, view.table().orElseThrow());
            if (round.seated(seat)) {
                var personal = view.personal().orElseThrow();
                assertEquals(round.hand(seat), personal.hand());
                if (seat == window.seat() && !round.paused() && table.remainingMillis() > 0) {
                    Decision decision = personal.decision().orElseThrow(
                            () -> new AssertionError("Acting seat missing decision: " + diagnostics(0)));
                    assertFalse("Acting seat must have at least one legal action: " + diagnostics(0),
                            decision.actions().isEmpty());
                } else {
                    assertTrue("Non-acting or paused seat must not receive decision", personal.decision().isEmpty());
                }
            }
        }
    }

    String diagnostics(long elapsedNanos) {
        int from = Math.max(0, history.size() - HISTORY_TAIL);
        List<String> hands = seats.clockwise().stream()
                .map(s -> "s" + s + "=" + round.handSize(s)).toList();
        return "round=" + roundId
                + ", turn=" + round.turn()
                + ", top=" + round.top().id()
                + ", colors=" + round.colors()
                + ", stock=" + round.stockSize()
                + ", penalty=" + round.penaltyAmount()
                + ", lightningPower=" + round.lightningPower()
                + ", lightningHit=" + round.awaitingLightning()
                + ", hands=" + hands
                + ", elapsedMs=" + (elapsedNanos / 1_000_000L)
                + ", tail=" + history.subList(from, history.size());
    }
}
