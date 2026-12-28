package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.session.WheelSessionFixture;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static org.junit.Assert.*;

public class RingBadgeTest {
    private static final UUID A = new UUID(1, 1);

    private static RingBadge badge(int count, int actor, int power) {
        return RingBadge.from(new SeatEntry(8, A, "A", count), table(actor, power), Optional.of(A));
    }

    private static Table table(int actor, int power) {
        return new Table(new Card(RED, CardKind.NUMBER, 1, 1), new TableColors(RED, RED),
                0, actor, false, 4, power, false, 5000, false, new PublicTimer(3, 15000));
    }

    @Test
    public void firstArrivalIsNotALastCard() {
        var entry = new SeatEntry(8, A, "A", 7);
        var first = RingBadge.from(entry, table(8, 0), Optional.empty(), Optional.of(A), 7,
                List.of(new Hand(2, 1, Optional.empty(), 0), new Hand(8, 0, Optional.of(A), 1)));
        assertEquals(1, first.count());
        assertFalse(first.single());
        assertFalse(first.fresh());
    }

    @Test
    public void staleAnnouncementDoesNotSurviveDrawingCards() {
        assertFalse(badge(10, 3, 0).single());
        assertTrue(badge(1, 8, 0).single());
        assertTrue(badge(1, 8, 0).fresh());
        assertFalse(badge(3, 8, 0).single());
        assertFalse(badge(3, 8, 0).fresh());
        assertEquals(124, badge(124, 8, 0).count());
    }

    @Test
    public void lightningFollowsActingSeatAndCanCoexistWithGold() {
        assertEquals(0, badge(1, 3, 2).power());
        assertEquals(3, badge(1, 8, 3).power());
        assertTrue(badge(1, 8, 3).single());
        assertEquals(0, badge(1, 3, 4).power());
        assertEquals(0, badge(1, 8, 0).power());
    }

    @Test
    public void avatarShowsThePowerUntilTheStrikeForBothOrdinaryAndWheelTurns() throws Exception {
        for (int rollSeed : List.of(2, 3)) {
            for (var card : List.of("red/1/1", WheelSessionFixture.WHEEL)) {
                verifyStormBadge(card, rollSeed, rollSeed == 3);
            }
        }
    }

    private static void verifyStormBadge(String card, int rollSeed, boolean hit) throws Exception {
        long[] now = {0};
        var game = WheelSessionFixture.start(3, 8, rollSeed, () -> now[0], 5, 40);
        var playback = new TabletopPlayback();
        playback.receive(game.tabletop(), List.of(), now[0]);
        var actor = WheelSessionFixture.A;
        var token = game.view(actor).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(actor, token, List.of(card)).accepted());
        playback.receive(game.tabletop(), game.drainFrame().actions(), now[0]);
        assertEquals(42, RingBadge.lightningSeat(game.view(null).table().orElseThrow(), Optional.of(playback.scene(0))));

        boolean wheel = card.equals(WheelSessionFixture.WHEEL);
        if (wheel) {
            var pending = RingPenalty.from(game.view(actor).table().orElseThrow(), Optional.of(playback.scene(500)));
            assertEquals(13, pending.seat());
            assertEquals(0, pending.amount());
            for (int step : List.of(2000, 1000, 1500, 1000)) {
                now[0] += step;
                assertTrue(game.tick());
                playback.receive(game.tabletop(), game.drainFrame().actions(), now[0]);
                if (now[0] == 2000) {
                    var braking = RingPenalty.from(game.view(actor).table().orElseThrow(), Optional.of(playback.scene(2999)));
                    assertEquals(pending, braking);
                } else if (now[0] == 3000) {
                    assertEquals(42, RingBadge.lightningSeat(game.view(null).table().orElseThrow(),
                            Optional.of(playback.scene(4499))));
                } else if (now[0] == 4500) {
                    assertEquals(-1, RingBadge.lightningSeat(game.view(null).table().orElseThrow(),
                            Optional.of(playback.scene(5000))));
                }
            }
        }

        var table = game.view(null).table().orElseThrow();
        boolean sawCheck = false, sawBurst = false;
        for (long t = now[0]; playback.hasMotion(t); t += 25) {
            var scene = playback.scene(t);
            int holder = RingBadge.lightningSeat(table, Optional.of(scene));
            if (scene.lightning().filter(s -> s.phase() == TabletopScene.LightningPhase.PASSING).isPresent()) {
                assertEquals(-1, holder);
            }
            if (scene.lightningCheck().isPresent()) {
                // B 在物理椅位 3，逻辑席为 13。判色时两种结果都必须显示同一个标记。
                assertEquals(13, holder);
                sawCheck = true;
            }
            if (scene.lightningStrike().isPresent()) {
                assertEquals(-1, holder);
                assertEquals(!wheel, scene.lightningStrike().orElseThrow().showpiece());
                sawBurst = true;
            }
        }
        assertTrue(sawCheck);
        assertEquals(hit, sawBurst);
        assertEquals(hit ? -1 : 13, RingBadge.lightningSeat(table, Optional.empty()));
    }
}
