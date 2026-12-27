package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.colorcards.tabletop.animation.ClearAnimation;
import dev.gameplat.common.client.colorcards.tabletop.animation.VictoryTiming;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.audio.CardCue.FINISH;
import static dev.gameplat.common.client.colorcards.audio.CardCue.SLAM;
import static dev.gameplat.common.client.colorcards.audio.CardCue.SWIRL;
import static dev.gameplat.common.client.colorcards.audio.CardCue.TAP;
import static dev.gameplat.common.client.colorcards.audio.CardCue.WHIP;
import static dev.gameplat.common.client.colorcards.audio.CardCue.WIN;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class ClosingSoundsTest {
    private final UUID table = UUID.randomUUID();
    private final UUID round = UUID.randomUUID();
    private final UUID winner = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final Settlement result = new Settlement(round, List.of(
            new Settlement.Entry(1, winner, Settlement.Outcome.WIN, 0),
            new Settlement.Entry(2, other, Settlement.Outcome.LOSS, 7)));
    private final Played number = new Played(1, RED, NUMBER, 3);

    private ColorCardsTabletop view(Phase phase) {
        boolean done = phase == Phase.SETTLED;
        return new ColorCardsTabletop(table, round, phase, new PublicPiles(100, 1, NUMBER, 2, RED, false),
                List.of(new Hand(1, 2, Optional.of(winner), done ? 0 : 5), new Hand(2, 0, Optional.of(other), 7)),
                done ? Optional.empty() : Optional.of(new PublicTurn(1, false, true, 0, Optional.empty())));
    }

    private TabletopPlayback playback(PublicAction.Event... cards) {
        var events = new ArrayList<>(List.of(cards));
        events.add(new PublicAction.RoundEnded(OptionalInt.of(1)));
        var table = new TabletopPlayback();
        table.receive(view(Phase.PLAYING), List.of(), 0);
        table.receive(view(Phase.SETTLED), List.of(new PublicAction(events)), 0);
        return table;
    }

    @Test
    public void sharedSlamAndPrivateFoldHaveSeparateClocksForEveryEnding() {
        check(300, List.of(WHIP, SLAM), number);
        check(300, List.of(WHIP, SLAM), new Played(1, NONE, WHEEL, -1));
        check(300, List.of(WHIP, SLAM), new Played(1, NONE, LIGHTNING, -1));
        check(300, List.of(WHIP, SLAM), new Played(1, RED, REVERSE, -1));
        check(300, List.of(WHIP, SLAM), new Played(1, NONE, SHIELD, -1));
        check(620, List.of(WHIP, TAP, TAP, TAP, TAP, SLAM),
                number, new Played(1, RED, NUMBER, 4), new Played(1, RED, NUMBER, 5),
                new Played(1, RED, NUMBER, 6), new Played(1, RED, NUMBER, 7));
        check(ClearAnimation.duration(5), List.of(SWIRL, SLAM),
                new Played(1, RED, CLEAR_COLOR, -1), new PublicAction.Cleared(1, 5));
    }

    private void check(int end, List<CardCue> expected, PublicAction.Event... cards) {
        var playback = playback(cards);
        var shared = new TableSounds();
        var heard = new ArrayList<CardCue>();
        var a = new ClosingSounds();
        var b = new ClosingSounds();
        a.arm(result, winner, 0);
        b.arm(result, other, 0);
        for (int ms = 0; ms < end + VictoryTiming.DURATION_MS; ms += 5) {
            var frame = playback.sample(ms).orElseThrow();
            var tone = shared.poll(frame).orElse(null);
            if (tone != null) {
                heard.add(tone.sample());
                if (tone.sample() == SLAM) {
                    assertEquals(end - 60, ms);
                    assertTrue(tone.gain() > 1);
                }
            }
            assertEquals(ms == end ? WIN : null, a.poll(frame, ms));
            assertEquals(ms == end ? FINISH : null, b.poll(frame, ms));
            assertNull(a.poll(frame, ms));
            assertNull(b.poll(frame, ms));
        }
        assertEquals(expected, heard);
    }

    @Test
    public void noRestartAfterLatePrivateResultDismissalOrInterruptedPublicMotion() {
        var playback = playback(number);
        var track = new ClosingSounds();
        track.arm(result, winner, 0);
        assertNull(track.poll(playback.sample(10).orElseThrow(), 10));
        assertNull(track.poll(null, 160));
        assertFalse(track.waiting());
        track.arm(result, other, 180);
        track.reset();
        assertNull(track.poll(playback.sample(300).orElseThrow(), 300));
        track.arm(result, winner, 600);
        assertNull(track.poll(playback.sample(600).orElseThrow(), 600));
        assertFalse(track.waiting());
        assertNull(track.poll(null, 750));
        track.reset();
        track.observeEnd(2000);
        track.arm(result, other, 4100);
        assertNull(track.poll(null, 4100));
        assertFalse(track.waiting());
    }
}
