package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.audio.CardCue.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class FunctionSoundsTest {
    private final UUID table = UUID.randomUUID();
    private final UUID round = UUID.randomUUID();
    private final PublicPiles top = new PublicPiles(97, 1, CardKind.NUMBER, 4, RED, false);

    private ColorCardsTabletop view(PublicPiles piles, Phase phase, int transition) {
        return new ColorCardsTabletop(table, round, phase, piles, List.of(
                new Hand(1, 0, Optional.empty(), 12), new Hand(2, 2, Optional.empty(), 7)),
                phase == Phase.SETTLED ? Optional.empty()
                        : Optional.of(new PublicTurn(1, false, true, 0, Optional.empty(), transition)));
    }

    private TabletopPlayback playback(ColorCardsTabletop after, PublicAction.Event... events) {
        var playback = new TabletopPlayback();
        playback.receive(view(top, Phase.PLAYING, 0), List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(events))), 0);
        return playback;
    }

    private static Optional<CardCue> cue(TabletopPlayback playback, TableSounds track, long now) {
        var sound = playback.sample(now).flatMap(track::poll);
        assertTrue(playback.sample(now).flatMap(track::poll).isEmpty());
        return sound.map(TableSounds.Tone::sample);
    }

    @Test
    public void reverseOnlyForConfirmedActiveChangesIncludingTheTwoSeatBonus() {
        var reverse = new PublicAction.Played(1, RED, CardKind.REVERSE, -1);
        var after = view(new PublicPiles(97, 2, CardKind.REVERSE, -1, RED, false), Phase.PLAYING, 0);
        var playback = playback(after, reverse, new CardEffect.Reversed(1, 2, false, false),
                new CardEffect.BonusGranted(1));
        var track = new TableSounds();
        assertEquals(WHIP, cue(playback, track, 0).orElseThrow());
        assertEquals(SLAM, cue(playback, track, 240).orElseThrow());
        assertEquals(REVERSE, cue(playback, track, 300).orElseThrow());
        assertTrue(cue(playback, track, 800).isEmpty());
        var defense = playback(after, reverse, new CardEffect.Reversed(1, 2, false, true),
                new CardEffect.PenaltySent(1, 2, CardKind.REVERSE, 2));
        assertEquals(COMPRESS, cue(defense, track, 300).orElseThrow());
        assertTrue(track.charging());
        assertTrue(cue(defense, track, 899).isEmpty());
        assertEquals(REBOUND, cue(defense, track, 900).orElseThrow());
        assertFalse(track.charging());

        var opening = new TabletopPlayback();
        opening.receive(after, List.of(), 0, true);
        assertTrue(cue(opening, track, 0).isEmpty());
        var deal = opening.openingBeat(0).orElseThrow();
        assertEquals(DEAL, track.opening(deal).orElseThrow().sample());
        assertEquals(SLAM, track.opening(opening.openingBeat(deal.revealAtMillis() + 240).orElseThrow())
                .orElseThrow().sample());
    }

    @Test
    public void skipStampFollowsTheActualSkipAfterLightningAndNeverTheBypass() {
        var skip = new PublicAction.Played(1, RED, CardKind.SKIP, -1);
        var after = view(top, Phase.PLAYING, 0);
        var playback = playback(after, skip, new LightningEffect.Passed(1, 2, true, 2),
                new LightningEffect.Checked(2, RED, RED, 2), new LightningEffect.Accepted(2, 2),
                new PublicAction.Drew(2, 2), new CardEffect.Skipped(1, 2));
        var track = new TableSounds();
        assertEquals(SLAM, cue(playback, track, 240).orElseThrow());
        assertEquals(CLOUD, cue(playback, track, 300).orElseThrow());
        assertEquals(CHARGE, cue(playback, track, 700).orElseThrow());
        assertEquals(THUNDER, cue(playback, track, 1200).orElseThrow());
        assertEquals(DRAW, cue(playback, track, 1600).orElseThrow());
        assertEquals(CATCH, track.landing(2000).orElseThrow().sample());
        assertTrue(cue(playback, track, 2000).isEmpty());
        assertTrue(cue(playback, track, 2319).isEmpty());
        assertEquals(STAMP, cue(playback, track, 2320).orElseThrow());
        assertTrue(cue(playback, track, 2370).isEmpty());
        var bypass = playback(after, skip, new CardEffect.PenaltySent(1, 2, CardKind.SKIP, 4));
        assertTrue(cue(bypass, track, 300).isEmpty());
        assertTrue(cue(bypass, track, 539).isEmpty());
        assertEquals(VAULT, cue(bypass, track, 540).orElseThrow());
        assertTrue(cue(bypass, track, 620).isEmpty()); // 主动跳过的落章点保持安静。
    }

    @Test
    public void compressedSkipRespectsContactWhileLateFramesAndInterruptedViewsStayQuiet() {
        var track = new TableSounds();
        var skipped = new CardEffect.Skipped(1, 2);
        var after = view(top, Phase.PLAYING, 300);
        var playback = playback(after, skipped);
        assertTrue(cue(playback, track, 119).isEmpty());
        assertEquals(STAMP, cue(playback, track, 120).orElseThrow());
        assertTrue(cue(playback(after, skipped), track, 240).isEmpty());
        assertTrue(cue(playback(view(top, Phase.PAUSED, 300), skipped), track, 120).isEmpty());
        var interrupted = playback(after, skipped);
        assertTrue(cue(interrupted, track, 100).isEmpty());
        interrupted.interrupt();
        assertTrue(cue(interrupted, track, 120).isEmpty());
    }

    @Test
    public void colorOnlyAtPublicConfirmationIncludingSameColorAndDrawFour() {
        for (var kind : List.of(CardKind.WILD, CardKind.WILD_DRAW_FOUR)) {
            var track = new TableSounds();
            var wild = new PublicAction.Played(1, NONE, kind, -1);
            var pending = view(new PublicPiles(97, 2, kind, -1, NONE, true), Phase.PLAYING, 0);
            var playback = playback(pending, wild);
            assertEquals(WHIP, cue(playback, track, 0).orElseThrow());
            assertEquals(SLAM, cue(playback, track, 240).orElseThrow());
            assertTrue(cue(playback, track, 500).isEmpty());
            // 手选和超时均只下发 ColorChosen，原色也应响一次。
            var confirmed = new CardEffect.ColorChosen(1, RED);
            var action = kind == CardKind.WILD ? new PublicAction(List.of(confirmed)) : new PublicAction(List.of(
                    confirmed, new CardEffect.PenaltySent(1, 2, CardKind.WILD_DRAW_FOUR, 4)));
            var after = view(new PublicPiles(97, 2, kind, -1, RED, false), Phase.PLAYING, 0);
            playback.receive(after, List.of(action), 500);
            assertEquals(BLOOM_RED, cue(playback, track, 500).orElseThrow());
            if (kind == CardKind.WILD) assertTrue(cue(playback, track, 1300).isEmpty());
            else assertEquals(TENSION, cue(playback, track, 1300).orElseThrow());
            var end = playback(view(top, Phase.SETTLED, 0), wild, new PublicAction.RoundEnded(OptionalInt.of(1)));
            assertEquals(SLAM, cue(end, track, 240).orElseThrow());
            assertTrue(cue(end, track, 300).isEmpty());
        }
    }

    @Test
    public void confirmedColorsEachUseOneDistinctPublicSoundAndNeverReplayLate() {
        Map.of(RED, BLOOM_RED, YELLOW, BLOOM_YELLOW, BLUE, BLOOM_BLUE, GREEN, BLOOM_GREEN).forEach((color, expected) -> {
            var piles = new PublicPiles(97, 2, CardKind.WILD, -1, color, false);
            var chosen = new CardEffect.ColorChosen(1, color);
            var after = view(piles, Phase.PLAYING, 0);
            var track = new TableSounds();
            var playback = playback(after, chosen);
            assertEquals(expected, cue(playback, track, 0).orElseThrow());
            assertTrue(cue(playback, track, 430).isEmpty());
            assertTrue(cue(playback(after, chosen), track, 150).isEmpty());
            assertTrue(cue(playback(view(piles, Phase.PAUSED, 0), chosen), track, 0).isEmpty());
            var interrupted = playback(after, chosen);
            interrupted.interrupt();
            assertTrue(cue(interrupted, track, 0).isEmpty());
        });
    }

    @Test
    public void colorSoundFollowsTheWholeAnimationSpanEvenWhenSampledBetweenTicks() {
        var piles = new PublicPiles(97, 2, CardKind.WILD, -1, BLUE, false);
        for (int span : List.of(800, 640, 400, 300)) {
            var playback = playback(view(piles, Phase.PLAYING, span), new CardEffect.ColorChosen(1, BLUE));
            var frame = playback.sample(25).orElseThrow();
            var tone = new TableSounds().poll(frame).orElseThrow().follow(frame, 25);
            assertEquals(BLOOM_BLUE, tone.sample());
            assertEquals(Math.min(2f, 800f / span), tone.pitch(), .001f);
        }
    }

    private TabletopPlayback clear(int extra, int transition, boolean won) {
        var card = new PublicAction.Played(1, RED, CardKind.CLEAR_COLOR, -1);
        var removed = new PublicAction.Cleared(1, extra + 1);
        if (won) return playback(view(top, Phase.SETTLED, 0), card, removed, new PublicAction.RoundEnded(OptionalInt.of(1)));
        return playback(view(top, Phase.PLAYING, transition), card, removed);
    }

    @Test
    public void clearWindsOnceByNumberOfBacksAndCutsOnTheOnlySlamEvenAtRoundEnd() {
        for (int extra : List.of(0, 1, 2, 3, 4, 5, 11)) {
            var playback = clear(extra, 0, extra == 11);
            var track = new TableSounds();
            var wind = playback.sample(0).flatMap(track::poll).orElseThrow();
            if (extra == 0) assertEquals(WHIP, wind.sample());
            else if (extra <= 2) assertEquals(new TableSounds.Tone(SWIRL, .58f, 1.03f), wind);
            else if (extra <= 4) assertEquals(new TableSounds.Tone(SWIRL, .79f, .76f), wind);
            else assertEquals(new TableSounds.Tone(SWIRL, 1, .70f), wind);
            int flight = TurnPacing.clearLead(extra + 1);
            assertTrue(cue(playback, track, flight).isEmpty());
            assertTrue(cue(playback, track, flight + 239).isEmpty());
            assertEquals(extra > 0, track.winding());
            assertEquals(SLAM, cue(playback, track, flight + 240).orElseThrow());
            assertFalse(track.winding());
            assertTrue(track.landing(flight + 300).isEmpty());
            assertTrue(cue(playback, track, flight + 300).isEmpty());
        }
    }

    @Test
    public void compressedClearStopsEvenIfTheWholeContactWindowFallsBetweenTicks() {
        var track = new TableSounds();
        var playback = clear(8, 280, false);
        assertEquals(SWIRL, cue(playback, track, 0).orElseThrow());
        assertTrue(cue(playback, track, 249).isEmpty());
        assertTrue(track.winding());
        assertEquals(NONE, playback.impact(258).clearColor());
        assertEquals(0, playback.impact(259).ageMillis());
        assertEquals(20, playback.impact(279).ageMillis());
        assertTrue(playback.sample(280).isEmpty());
        assertEquals(21, playback.impact(280).ageMillis());
        assertEquals(22, playback.impact(281).ageMillis());
        assertEquals(SLAM, track.landing(280).orElseThrow().sample());
        assertFalse(track.winding());
        assertTrue(track.landing(300).isEmpty());
        var late = clear(8, 280, false);
        assertTrue(cue(late, track, 130).isEmpty());
        assertFalse(track.winding());
        assertTrue(cue(late, track, 258).isEmpty());
        assertEquals(SLAM, cue(late, track, 259).orElseThrow());
    }
}
