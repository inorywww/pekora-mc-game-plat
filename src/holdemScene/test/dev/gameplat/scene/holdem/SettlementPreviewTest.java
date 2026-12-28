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
    public void onlyNewShowdownFlipsAfterTheAnnouncement() {
        int start = SPLIT.endBetAt();
        assertEquals(0, new SettlementMotion(SPLIT, start + 800).flip(1, 0), 0);
        var mid = new SettlementMotion(SPLIT, start + 1100);
        assertEquals(1, mid.sides(), 0);
        assertTrue(mid.flip(1, 0) > mid.flip(3, 1));
        var shown = new SettlementMotion(SPLIT, start + 1600);
        assertEquals(1, shown.flip(3, 1), 0);
        assertEquals(0, shown.result(), 0);
        assertEquals(1, new SettlementMotion(FINAL, 0).flip(2, 1), 0);
        assertEquals(0, new SettlementMotion(FOLD, FOLD.readAt()).flip(7, 0), 0);
        assertTrue(FOLD.board.isEmpty());
    }

    @Test
    public void refundAndPayoutArriveOnceBeforeExpansion() {
        assertEquals(920, FOLD.table(FOLD.endBetAt() + 1019, false).self().balance());
        assertEquals(980, FOLD.table(FOLD.endBetAt() + 1020, false).self().balance());
        for (var scene : values()) {
            int start = scene.payAt(), end = start + SettlementMotion.PAY;
            assertEquals(scene.pot, scene.table(start - 1, false).centerPot());
            assertEquals(0, scene.table(start, false).centerPot());
            assertEquals(1, new SettlementMotion(scene, start).separation(), 0);
            assertEquals(scene.winners, scene.table(start, false).awards());
            assertEquals(0, new SettlementMotion(scene, end).height(), 0);
            for (int i : scene.winners.keySet()) {
                var row = scene.rows.get(i);
                assertEquals(row.balance() - row.won(), scene.table(end - 1, false).seats().get(i).balance());
                assertEquals(row.balance(), scene.table(end, false).seats().get(i).balance());
            }
        }
    }

    @Test
    public void boardArrivesBeforeCaptionAndButtonsFinishLast() {
        for (var scene : values()) {
            var prev = new SettlementMotion(scene, scene.readAt() - SettlementMotion.EXPAND);
            for (int ms = prev.ms() + 1; ms <= scene.readAt(); ms++) {
                var now = new SettlementMotion(scene, ms);
                assertTrue(now.height() >= prev.height() && now.height() - prev.height() < .004f);
                assertTrue(now.boardMove() >= prev.boardMove() && now.boardMove() - prev.boardMove() < .004f);
                assertTrue(now.boardCaption() == 0 || now.boardMove() == 1);
                assertTrue(now.buttons() == 0 || now.summary() == 1 && now.title() == 1);
                assertEquals(ms == scene.readAt(), now.buttons() == 1);
                prev = now;
            }
            assertEquals(1, prev.height(), 0);
            assertEquals(1, prev.rows(), 0);
        }
    }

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
