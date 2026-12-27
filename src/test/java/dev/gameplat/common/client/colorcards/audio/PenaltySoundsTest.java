package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.colorcards.audio.TableSounds.Tone;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.audio.CardCue.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static org.junit.Assert.*;

public class PenaltySoundsTest {
    private final UUID table = UUID.randomUUID();
    private final UUID round = UUID.randomUUID();
    private final TableSounds track = new TableSounds();

    private ColorCardsTabletop view(int penalty, int transition) {
        return new ColorCardsTabletop(table, round, Phase.PLAYING,
                new PublicPiles(107, 1, CardKind.DRAW_TWO, -1, RED, false),
                List.of(new Hand(1, 0, Optional.empty(), 7), new Hand(2, 2, Optional.empty(), 7)),
                Optional.of(new PublicTurn(1, false, true, penalty, Optional.empty(), transition)));
    }

    private TabletopPlayback start(int amount, int transition, PublicAction.Event... events) {
        var playback = new TabletopPlayback();
        playback.receive(view(amount, 0), List.of(), 0);
        playback.receive(view(0, transition), List.of(new PublicAction(List.of(events))), 0);
        return playback;
    }

    private Optional<Tone> cue(TabletopPlayback playback, long now) {
        var sound = playback.sample(now).flatMap(track::poll);
        assertTrue(playback.sample(now).flatMap(track::poll).isEmpty());
        return sound;
    }

    @Test
    public void freshAttacksTightenAndEveryStackHitsLowerAtContact() {
        var two = start(0, 0, new CardEffect.PenaltySent(1, 2, CardKind.DRAW_TWO, 2));
        var four = start(0, 0, new CardEffect.PenaltySent(1, 2, CardKind.WILD_DRAW_FOUR, 4));
        assertEquals(TENSION, cue(two, 0).orElseThrow().sample());
        assertTrue(cue(two, 120).isEmpty());
        assertEquals(TENSION, cue(four, 0).orElseThrow().sample());
        float previousPitch = 2;
        float previousGain = 0;
        for (int amount : List.of(4, 6, 8, 10)) {
            var via = amount == 6 ? CardKind.WILD_DRAW_FOUR : CardKind.DRAW_TWO;
            var stack = start(amount - (amount == 6 ? 4 : 2), 0, new CardEffect.PenaltySent(1, 2, via, amount));
            assertTrue(cue(stack, 0).isEmpty());
            assertTrue(cue(stack, 179).isEmpty());
            var impact = cue(stack, 180).orElseThrow();
            assertEquals(THUD, impact.sample());
            assertTrue(impact.pitch() < previousPitch);
            assertTrue(impact.gain() > previousGain);
            previousPitch = impact.pitch();
            previousGain = impact.gain();
            assertTrue(cue(stack, 200).isEmpty());
        }
    }

    @Test
    public void maxHasOneClaspAndPassingOrReturningTheSameStackNeverClosesItAgain() {
        var playback = start(10, 0, new CardEffect.PenaltySent(1, 2, CardKind.DRAW_TWO, 12),
                new CardEffect.PenaltySent(2, 1, CardKind.SKIP, 12),
                new CardEffect.Reversed(1, 2, false, true), new CardEffect.PenaltySent(1, 2, CardKind.REVERSE, 12));
        assertTrue(cue(playback, 179).isEmpty());
        assertEquals(CLASP, cue(playback, 180).orElseThrow().sample());
        assertTrue(cue(playback, 210).isEmpty());
        assertTrue(cue(playback, 839).isEmpty());
        assertEquals(VAULT, cue(playback, 840).orElseThrow().sample());
        assertTrue(cue(playback, 1399).isEmpty());
        assertEquals(COMPRESS, cue(playback, 1400).orElseThrow().sample());
        assertTrue(cue(playback, 1999).isEmpty());
        assertEquals(REBOUND, cue(playback, 2000).orElseThrow().sample());
        assertTrue(cue(playback, 2180).isEmpty());
    }

    @Test
    public void firstLargeReturnSpendsBothHalvesOfTheSameHighlightEvenAcrossSnapshots() {
        var playback = new TabletopPlayback();
        playback.receive(view(8, 0), List.of(), 0);
        var first = new PublicAction(List.of(new CardEffect.Reversed(1, 2, false, true),
                new CardEffect.PenaltySent(1, 2, CardKind.REVERSE, 8)));
        playback.receive(view(8, 0), List.of(first), 0);
        var windup = cue(playback, 0).orElseThrow();
        assertEquals(COMPRESS, windup.sample());
        assertTrue(track.charging());
        assertTrue(cue(playback, 599).isEmpty());
        var strong = cue(playback, 600).orElseThrow();
        assertEquals(REBOUND, strong.sample());
        assertFalse(track.charging());

        var second = new PublicAction(List.of(new CardEffect.Reversed(2, 1, true, true),
                new CardEffect.PenaltySent(2, 1, CardKind.REVERSE, 8)));
        playback.receive(view(8, 0), List.of(second), 1250);
        assertTrue(cue(playback, 1250).orElseThrow().gain() < windup.gain());
        var lighter = cue(playback, 1850).orElseThrow();
        assertEquals(REBOUND, lighter.sample());
        assertTrue(lighter.gain() < strong.gain());
        assertTrue(lighter.pitch() > strong.pitch());

        var accept = new PublicAction(List.of(new CardEffect.PenaltySent(1, 2, CardKind.WILD_DRAW_FOUR, 12),
                new CardEffect.PenaltyAccepted(2, 12)));
        playback.receive(view(0, 0), List.of(accept), 2500);
        assertTrue(cue(playback, 2544).isEmpty());
        assertEquals(CLASP, cue(playback, 2545).orElseThrow().sample());
        assertTrue(cue(playback, 2694).isEmpty());
        assertEquals(new Tone(SNAP, .78f, 1), cue(playback, 2695).orElseThrow());
    }

    @Test
    public void compressedDirectAcceptanceHasOneBreakAtTheVisualBeatAndOnlyOneLastCatch() {
        var playback = start(10, 600, new CardEffect.PenaltySent(1, 2, CardKind.DRAW_TWO, 12),
                new CardEffect.PenaltyAccepted(2, 12), new PublicAction.Drew(2, 12));
        // 150 + 250 + 800 毫秒压到一半。首次触碰和断带都在各自的第 45 毫秒。
        assertTrue(cue(playback, 22).isEmpty());
        assertEquals(CLASP, cue(playback, 23).orElseThrow().sample());
        assertTrue(cue(playback, 97).isEmpty());
        assertEquals(new Tone(SNAP, 1, .87f), cue(playback, 98).orElseThrow());
        assertTrue(cue(playback, 199).isEmpty());
        assertEquals(DRAW, cue(playback, 200).orElseThrow().sample());
        assertEquals(STACK, cue(playback, 325).orElseThrow().sample());
        assertTrue(track.landing(599).isEmpty());
        assertEquals(CATCH, track.landing(600).orElseThrow().sample());
        assertTrue(track.landing(600).isEmpty());
    }

    @Test
    public void lightningDrawFinishesBeforeTheOrdinaryPenaltyBreaksAndDealsItsOwnCards() {
        var playback = start(0, 0, new CardEffect.PenaltySent(1, 2, CardKind.DRAW_TWO, 2),
                new LightningEffect.Passed(1, 2, true, 2), new LightningEffect.Checked(2, RED, RED, 2),
                new LightningEffect.Accepted(2, 2), new PublicAction.Drew(2, 2),
                new CardEffect.PenaltyAccepted(2, 2), new PublicAction.Drew(2, 2));
        assertEquals(TENSION, cue(playback, 0).orElseThrow().sample());
        // 同一批 3300 ms 按播放上限压到 3000 ms。两次收牌分开，断带占 2090～2636 ms。
        assertEquals(CLOUD, cue(playback, 545).orElseThrow().sample());
        assertEquals(CHARGE, cue(playback, 909).orElseThrow().sample());
        assertEquals(THUNDER, cue(playback, 1363).orElseThrow().sample());
        assertEquals(DRAW, cue(playback, 1727).orElseThrow().sample());
        assertTrue(track.landing(2089).isEmpty());
        assertEquals(CATCH, track.landing(2090).orElseThrow().sample());
        assertTrue(cue(playback, 2188).isEmpty());
        assertEquals(SNAP, cue(playback, 2189).orElseThrow().sample());
        assertTrue(cue(playback, 2635).isEmpty());
        assertEquals(DRAW, cue(playback, 2636).orElseThrow().sample());
        assertTrue(track.landing(2999).isEmpty());
        assertEquals(CATCH, track.landing(3000).orElseThrow().sample());
        assertTrue(track.landing(3001).isEmpty());
    }

    @Test
    public void lateAndInterruptedFramesNeverReplayAndEmptyStockDoesNotInventADeal() {
        var late = start(10, 0, new CardEffect.PenaltySent(1, 2, CardKind.DRAW_TWO, 12));
        assertTrue(cue(late, 0).isEmpty());
        assertTrue(cue(late, 330).isEmpty()); // 180 ms 撞击后已过 150 ms 起音窗口。
        var interrupted = start(6, 0, new CardEffect.PenaltyAccepted(1, 6));
        assertTrue(cue(interrupted, 0).isEmpty());
        interrupted.interrupt();
        assertTrue(cue(interrupted, 108).isEmpty());
        var empty = start(2, 0, new CardEffect.PenaltyAccepted(1, 2));
        assertTrue(cue(empty, 107).isEmpty());
        assertEquals(SNAP, cue(empty, 108).orElseThrow().sample());
        assertTrue(cue(empty, 109).isEmpty());
        assertTrue(cue(empty, 600).isEmpty());
        assertTrue(track.landing(600).isEmpty());
        var winner = start(12, 0, new PublicAction.Played(1, RED, CardKind.REVERSE, -1),
                new PublicAction.RoundEnded(OptionalInt.of(1)));
        assertEquals(WHIP, cue(winner, 0).orElseThrow().sample());
        assertEquals(SLAM, cue(winner, 240).orElseThrow().sample());
        assertTrue(cue(winner, 300).isEmpty());
    }
}
