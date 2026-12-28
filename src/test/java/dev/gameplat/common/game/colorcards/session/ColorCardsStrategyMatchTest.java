package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.view.Settlement.Outcome;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import static dev.gameplat.engine.control.SeatControl.ComputerRole.*;
import static org.junit.Assert.*;

public class ColorCardsStrategyMatchTest {
    private static final UUID TABLE = new UUID(33, 0);
    private static final List<Member> SEATS = List.of(
            new Member(new UUID(33, 1), 0, 42), new Member(new UUID(33, 2), 1, 5),
            new Member(new UUID(33, 3), 2, 60), new Member(new UUID(33, 4), 3, 13),
            new Member(new UUID(33, 5), 7, 17), new Member(new UUID(33, 6), 4, 72),
            new Member(new UUID(33, 7), 6, 2), new Member(new UUID(33, 8), 5, 81));
    private long now;
    private int settlements;

    @Test
    public void allDecksAndPlayerCountsFinishWithoutTimingOutAnIllegalChoice() {
        for (var deck : StandardDeck.values()) {
            int max = deck == StandardDeck.WHEEL ? 8 : 4;
            for (int count = 2; count <= max; count++) {
                var members = SEATS.subList(0, count);
                var clockwise = members.stream().sorted(Comparator.comparingInt(m -> ColorCards.CHAIRS.rank(m.chairIndex())))
                        .map(Member::seatId).toList();
                int longest = 0, wheels = 0;
                for (int seed = 0; seed < 40; seed++) {
                    var random = RoundRandom.seeded(seed, clockwise, deck);
                    var game = ColorCardsSession.start(TABLE, members, Map.of(), random, () -> now, () -> settlements++);
                    var strategySeeds = new Random(910000L + seed);
                    for (var member : members) {
                        var role = member.seatId() == 5 && seed % 2 == 1 ? DISCONNECTED_PLAYER : REGULAR;
                        assertTrue(game.assignComputer(member.seatId(), SeatControl.computer(member.playerId()),
                                role, strategySeeds.nextLong()));
                    }
                    String label = deck + " players=" + count + " seed=" + seed;
                    int previous = settlements;
                    int steps = 0;
                    try {
                        while (game.isActive() && steps++ < 2000) {
                            // 3 秒内必有展示、无解或策略推进。若选牌被拒，直接失败，不能靠 30 秒超时兜底。
                            now += 3000;
                            assertTrue("No change", game.serverTick());
                            for (var action : game.drainFrame().actions()) {
                                for (var event : action.events()) if (event instanceof CardEffect.WheelStarted) wheels++;
                            }
                        }
                        assertTrue(game.isSettled());
                        assertEquals(previous + 1, settlements);
                        assertFalse(game.serverTick());
                        var entries = game.view(null).settlement().orElseThrow().entries();
                        assertEquals(count, entries.size());
                        assertTrue(entries.stream().allMatch(e -> e.outcome() == Outcome.DRAW)
                                || entries.stream().filter(e -> e.outcome() == Outcome.WIN && e.remaining() == 0).count() == 1);
                    } catch (AssertionError | RuntimeException error) {
                        throw new AssertionError(label + " step=" + steps + " board=" + game.tabletop(), error);
                    }
                    longest = Math.max(longest, steps);
                }
                System.out.printf("color %s seats=%d games=40 maxSteps=%d wheels=%d%n", deck, count, longest, wheels);
                if (deck == StandardDeck.WHEEL) assertTrue(wheels > 0);
                else assertEquals(0, wheels);
            }
        }
        assertEquals(520, settlements);
    }
}
