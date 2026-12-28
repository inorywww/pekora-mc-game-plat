package dev.gameplat.scene.holdem;

import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.betting.BettingEnd;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import dev.gameplat.engine.games.texasholdem.settlement.PotDivision;
import org.junit.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;

import static dev.gameplat.scene.holdem.LongTable.*;
import static org.junit.Assert.*;

public class PreviewTest {
    @Test
    public void rotationsKeepChairFacingBoardOrderAndOneBlockAisle() {
        for (int r = 0; r < 4; r++) {
            int wide = r % 2 == 0 ? 7 : 5;
            int deep = 12 - wide;
            var positions = new HashSet<Point>();
            int diagonal = 0;
            for (int i = 0; i < 8; i++) {
                Point p = chair(i).turn(r);
                assertTrue(positions.add(p));
                assertTrue(Math.abs(p.x()) <= wide / 2 && Math.abs(p.z()) <= deep / 2);
                assertTrue(Math.abs(p.x()) == wide / 2 || Math.abs(p.z()) == deep / 2);
                if (p.x() != 0 && p.z() != 0) diagonal++;
                double a = Math.toRadians(chair(i).yaw() + 90 * r);
                assertEquals(0, p.x() * Math.cos(a) + p.z() * Math.sin(a), 1e-6);
                assertTrue(p.x() * Math.sin(a) - p.z() * Math.cos(a) > 0);
                for (var stack : List.of(local(i, .36, .07), local(i, .32, .39), local(i, -.36, .07), pot())) {
                    var q = stack.turn(r);
                    assertTrue(Math.abs(q.x()) + .105 < (wide - 2) / 2.0);
                    assertTrue(Math.abs(q.z()) + .105 < (deep - 2) / 2.0);
                }
                for (double x : new double[]{-.207, .207}) {
                    for (double z : new double[]{-.147, .147}) {
                        var q = local(i, x, z);
                        assertTrue(Math.hypot(Math.max(0, Math.abs(q.x()) - 1), q.z()) < 1.28);
                    }
                }
            }
            assertEquals(4, diagonal);
            assertEquals(0, board(2).turn(r).x(), 0);
            assertEquals(0, board(2).turn(r).z(), 0);
            for (int i = 0; i < 5; i++) {
                var p = board(i).turn(r);
                double dist = (i - 2) * .32;
                assertEquals(dist * Math.cos(r * Math.PI / 2), p.x(), 1e-6);
                assertEquals(dist * Math.sin(r * Math.PI / 2), p.z(), 1e-6);
            }
            assertEquals(r % 2 == 0 ? 8 : 6, wide / 2 + wide / 2 + 2);
            assertEquals(7, wide / 2 + deep / 2 + 2);
        }
    }

    @Test
    public void samplesMatchActualThirdGroupPayouts() {
        for (int n : List.of(2, 4, 8)) {
            var f = Samples.at(n, 5, 12600);
            var invested = new HashMap<Integer, Integer>();
            var values = new HashMap<Integer, BestFive>();
            var seen = new HashSet<>(f.board());
            for (var s : f.seats()) {
                invested.put(s.chair(), s.invested());
                for (var card : s.cards()) assertTrue(seen.add(card));
                if (!s.folded()) values.put(s.chair(), BestFive.evaluate(Stream.concat(f.board().stream(),
                        s.cards().stream()).map(HoldemCard::fromId).toList()));
            }
            var end = new BettingEnd(values.keySet(), invested);
            var order = f.seats().stream().map(DemoFrame.Seat::chair).toList();
            List<Pot> pots = PotDivision.split(end, order, values);
            assertEquals(pots.size(), f.poolCount());
            assertEquals(end.matchedPot(), f.pot());
            assertEquals(12600 + 3000 + 1000 * (pots.size() - 1), f.duration());
            for (int i = 0; i < pots.size(); i++) {
                assertEquals(pots.get(i).awards(), Samples.at(n, 5, 12600 + i * 1500).awards());
            }
            assertEquals(0, Samples.at(n, 5, f.duration() - 1).pot());
        }
    }

    @Test
    public void scrubbingDoesNotDoubleChargeOrExposeFoldedHands() {
        for (int n : List.of(2, 4, 8)) {
            for (int ms = Samples.duration(n) - 1; ms >= 0; ms -= 20) {
                var f = Samples.at(n, 5, ms);
                assertEquals(n * 1000, f.pot() + f.seats().stream().mapToInt(DemoFrame.Seat::balance).sum());
                assertTrue(f.seats().stream().noneMatch(s -> s.balance() < 0 || s.paid() > s.invested()));
                assertEquals(f.pot(), f.centerPot() + f.seats().stream().mapToInt(DemoFrame.Seat::paid).sum());
                assertEquals(ms >= (n == 4 ? 12600 : 7000), f.showdown());
                assertEquals(f.showdown() ? (n == 2 ? 2 : n == 4 ? 3 : 4) : 0,
                        f.seats().stream().filter(f::revealed).count());
                assertEquals(ms < 8000 ? 0 : ms < 10000 ? 3 : ms < 12000 ? 4 : 5, f.board().size());
                if (n != 2) {
                    for (int viewer : List.of(3, 6)) {
                        var other = Samples.at(n, viewer, ms);
                        assertEquals(f.seats(), other.seats());
                        assertEquals(f.awards(), other.awards());
                        assertEquals(f.board(), other.board());
                    }
                }
            }
        }
        assertEquals(DemoFrame.Panel.AMOUNT, Samples.at(2, 5, 3200).panel());
        assertEquals(DemoFrame.Panel.CONFIRM, Samples.at(2, 5, 4800).panel());
        assertEquals(20, Samples.at(8, 6, 2100).self().paid());
        assertEquals(300, Samples.at(8, 6, 6000).self().paid());
        assertEquals(343, Samples.at(4, 5, 13000).awards().values().stream().mapToInt(i -> i).sum());
    }
}
