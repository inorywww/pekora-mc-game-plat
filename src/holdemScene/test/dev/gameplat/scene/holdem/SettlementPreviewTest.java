package dev.gameplat.scene.holdem;

import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.betting.BettingEnd;
import dev.gameplat.engine.games.texasholdem.settlement.PotDivision;
import org.junit.Test;

import java.util.HashMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static dev.gameplat.scene.holdem.SettlementScene.*;
import static org.junit.Assert.*;

public class SettlementPreviewTest {
    @Test
    public void actualRulesAgreeWithFixtures() {
        for (var scene : SettlementScene.values()) {
            var invested = new HashMap<Integer, Integer>();
            var best = new HashMap<Integer, BestFive>();
            for (int i = 0; i < scene.rows.size(); i++) {
                var row = scene.rows.get(i);
                invested.put(i, row.invested());
                if (!row.cards().isEmpty()) best.put(i, BestFive.evaluate(
                        Stream.concat(scene.board.stream(), row.cards().stream()).map(HoldemCard::fromId).toList()));
            }
            var end = new BettingEnd(scene == FOLD ? scene.winners.keySet() : best.keySet(), invested);
            var order = IntStream.rangeClosed(1, scene.rows.size()).map(i -> (i + scene.dealer) % scene.rows.size())
                    .boxed().toList();
            var pots = PotDivision.split(end, order, best);
            assertEquals(1, pots.size());
            assertEquals(scene.winners, pots.get(0).awards());
            for (int i : order) assertEquals(end.refund(i), scene.rows.get(i).refund());
            assertEquals(0, scene.rows.stream().mapToInt(Row::net).sum());
            assertEquals(scene == FINAL, scene.rows.stream().anyMatch(r -> r.balance() == 0));
            assertEquals(scene == FOLD ? 30 : 40, scene.rows.get(scene.viewer).net());
        }
    }

    @Test
    public void countdownAndClicksWaitForCompleteView() {
        for (var scene : SettlementScene.values()) {
            var p = new Playback(scene);
            p.advance(scene.readAt() - 1);
            assertFalse(p.click());
            p.advance(scene.readAt());
            assertEquals(scene.seconds, p.remaining());
            assertTrue(p.click());
            assertFalse(p.click());
            if (scene == SPLIT) {
                assertEquals(-1, p.exit);
                p.advance(scene.readAt() + 7600);
                assertEquals(3, p.ready);
                assertEquals(-1, p.exit);
                p.advance(scene.readAt() + 7700);
                assertEquals(4, p.ready);
            }
            assertEquals(p.elapsed, p.exit);
        }
    }

    @Test
    public void escapeReturnsOnlyFromVisibleLastHand() {
        var p = new Playback(FINAL);
        assertTrue(p.escape());
        assertEquals(-1, p.exit);
        p.advance(FINAL.readAt() + 2000);
        assertTrue(p.escape());
        assertEquals(p.elapsed, p.exit);
        assertFalse(p.click());
        assertFalse(new Playback(SPLIT).escape());
    }

    @Test
    public void noClickExpiresOnlyBetweenHands() {
        for (var scene : SettlementScene.values()) {
            var p = new Playback(scene);
            if (scene == FINAL) {
                p.advance(360000);
                assertEquals(-1, p.exit);
                assertTrue(p.click());
            } else {
                int end = scene.readAt() + scene.seconds * 1000;
                p.advance(end - 1);
                assertEquals(1, p.remaining());
                assertEquals(-1, p.exit);
                p.advance(end);
                assertEquals(end, p.exit);
                assertFalse(p.click());
            }
        }
    }
}
