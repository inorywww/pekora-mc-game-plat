package dev.gameplat.common.game.doudizhu.session;

import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import static dev.gameplat.engine.control.SeatControl.ComputerRole.*;
import static org.junit.Assert.*;

public class DoudizhuStrategyMatchTest {
    private static final List<Member> SEATS = List.of(
            new Member(new UUID(12, 1), 3, 42), new Member(new UUID(12, 2), 1, 5),
            new Member(new UUID(12, 3), 0, 60));
    private long now;
    private int settlements;

    @Test
    public void completeGamesUseBothSidesAndOnlyAutoPassUsesTheRuleTimeout() {
        int wins = 0, forced = 0, doubles = 0, bombs = 0, robbed = 0, longest = 0;
        var landlords = new HashSet<Integer>();
        for (int seed = 0; seed < 240; seed++) {
            var game = DoudizhuSession.start(new UUID(12, 0), SEATS, Map.of(), seed, () -> now,
                    () -> settlements++, () -> {});
            var strategySeeds = new Random(920000L + seed);
            for (var member : SEATS) {
                var role = member.seatId() == 5 && seed % 2 == 1 ? DISCONNECTED_PLAYER : REGULAR;
                assertTrue(game.assignComputer(member.seatId(), SeatControl.computer(member.playerId()),
                        role, strategySeeds.nextLong()));
            }
            var round = game.round();
            int steps = 0;
            try {
                while (game.isActive() && steps++ < 500) {
                    var phase = round.phase();
                    now += switch (phase) {
                        case CALL, ROB, DOUBLE, LEAD -> 2_000;
                        case FOLLOW -> 3_000;
                        default -> round.remainingMillis();
                    };
                    assertTrue("Decision rejected or display stalled", game.serverTick());
                    if (phase == Phase.DOUBLE) assertEquals(Phase.SHOW_DOUBLES, round.phase());
                }
                assertTrue(game.isSettled());
                assertFalse(game.serverTick());
                assertEquals(seed + 1, settlements);
                var result = round.settlement().orElseThrow();
                assertEquals(0, round.handSize(result.finisher()));
                assertEquals(0, result.points().values().stream().mapToInt(Integer::intValue).sum());
                assertEquals(54, round.played().size() + SEATS.stream().mapToInt(m -> round.handSize(m.seatId())).sum());
                landlords.add(result.landlord());
                if (result.landlordWon()) wins++;
                if (result.bidMultiplier() > 1) robbed++;
                if (result.doubles().containsValue(true)) doubles++;
                if (round.forced()) forced++;
                bombs += result.bombs();
                longest = Math.max(longest, steps);
            } catch (AssertionError | RuntimeException error) {
                throw new AssertionError("seed=" + seed + " step=" + steps + " phase=" + round.phase()
                        + " target=" + round.targetCards() + " played=" + round.played(), error);
            }
        }
        System.out.printf("poker games=240 landlordWins=%d forced=%d robbed=%d doubled=%d bombs=%d maxSteps=%d%n",
                wins, forced, robbed, doubles, bombs, longest);
        assertEquals(3, landlords.size());
        assertTrue(wins > 0 && wins < 240);
        assertTrue(robbed > 0 && doubles > 0 && bombs > 0);
    }
}
