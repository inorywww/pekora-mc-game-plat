package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.animation.DealTiming;
import dev.gameplat.common.client.colorcards.tabletop.playback.OpeningBeat;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.sync.TabletopTracker;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.audio.CardCue.*;
import static dev.gameplat.engine.games.colorcards.event.CardEffect.ShieldUse.*;
import static org.junit.Assert.*;

public class TableSoundsTest {
    private final ColorCardsTabletop view = new ColorCardsTabletop(UUID.randomUUID(), UUID.randomUUID(), Phase.PLAYING,
            new PublicPiles(107, 1, CardKind.NUMBER, 7, CardColor.RED, false),
            List.of(new Hand(1, 0, Optional.empty(), 7), new Hand(2, 2, Optional.empty(), 7)),
            Optional.of(new PublicTurn(1, false, true, 0, Optional.empty())));
    private final PublicAction.Played number = new PublicAction.Played(1, CardColor.RED, CardKind.NUMBER, 2);
    private final PublicAction.Played shield = new PublicAction.Played(1, CardColor.NONE, CardKind.SHIELD, -1);

    @Test
    public void normalTransitionFinishesTheCatchOnceEvenWhenNextDecisionIsEarly() {
        var playback = new TabletopPlayback();
        var finalView = new ColorCardsTabletop(view.tableId(), view.roundId(), Phase.PLAYING,
                new PublicPiles(99, 1, CardKind.NUMBER, 7, CardColor.RED, false),
                List.of(new Hand(1, 0, Optional.empty(), 15), view.hands().get(1)), view.turn());
        var transition = new ColorCardsTabletop(view.tableId(), view.roundId(), Phase.PLAYING,
                finalView.piles(), finalView.hands(), Optional.of(new PublicTurn(1, false, true, 0, Optional.empty(), 1000)));
        playback.receive(view, List.of(), 0);
        playback.receive(transition, List.of(new PublicAction(List.of(new CardEffect.PenaltyAccepted(1, 8),
                new PublicAction.Drew(1, 8)))), 0);
        var track = new TableSounds();
        var times = playback.landings();
        track.poll(playback.sample(930).orElseThrow());
        assertTrue(track.landing(968).isEmpty());
        playback.receive(finalView, List.of(), 969);
        assertEquals(CATCH, track.landing(970, times.completedAt()).orElseThrow().sample());
        assertTrue(track.landing(1000, times.completedAt()).isEmpty());
    }

    private List<CardCue> sounds(PublicAction.Event... events) {
        var playback = new TabletopPlayback();
        playback.receive(view, List.of(), 0);
        playback.receive(view, List.of(new PublicAction(List.of(events))), 0);
        var track = new TableSounds();
        var out = new ArrayList<CardCue>();
        for (int ms = 0; ms <= 3000; ms += 50) {
            track.landing(ms).map(TableSounds.Tone::sample).ifPresent(out::add);
            assertTrue(track.landing(ms).isEmpty());
            playback.sample(ms).flatMap(track::poll).map(TableSounds.Tone::sample).ifPresent(out::add);
            assertTrue(playback.sample(ms).flatMap(track::poll).isEmpty());
        }
        return out;
    }

    @Test
    public void eachGroupStartsWithAirAndFinishesWithOneImpactEvenOnTheLastPlay() {
        for (int count = 1; count <= 5; count++) {
            var expected = new ArrayList<>(List.of(WHIP));
            expected.addAll(Collections.nCopies(count - 1, TAP));
            expected.add(SLAM);
            assertEquals(expected, sounds(Collections.nCopies(count, number).toArray(PublicAction.Event[]::new)));
        }
        assertEquals(List.of(SWIRL, SLAM), sounds(new PublicAction.Played(1, CardColor.BLUE, CardKind.CLEAR_COLOR, -1),
                new PublicAction.Cleared(1, 5)));
        assertEquals(List.of(WHIP, SLAM), sounds(number, new PublicAction.RoundEnded(OptionalInt.of(1))));
        assertEquals(List.of(WHIP, SLAM), sounds(new PublicAction.Played(1, CardColor.NONE, CardKind.WHEEL, -1),
                new PublicAction.RoundEnded(OptionalInt.of(1))));
    }

    @Test
    public void straightUsesActualTouchTimesAndGetsHeavierEvenWhenAlreadySettled() {
        var playback = new TabletopPlayback();
        playback.receive(view, List.of(), 0);
        var events = new ArrayList<PublicAction.Event>();
        for (int i = 5; i > 0; i--) events.add(new PublicAction.Played(1, CardColor.RED, CardKind.NUMBER, i));
        events.add(new PublicAction.RoundEnded(OptionalInt.of(1)));
        var after = new ColorCardsTabletop(view.tableId(), view.roundId(), Phase.SETTLED,
                view.piles(), view.hands(), Optional.empty());
        playback.receive(after, List.of(new PublicAction(events)), 0);
        var track = new TableSounds();
        assertEquals(WHIP, playback.sample(0).flatMap(track::poll).orElseThrow().sample());
        float gain = 0;
        for (int i = 0; i < 5; i++) {
            int ms = 240 + 80 * i;
            assertTrue(playback.sample(ms - 1).flatMap(track::poll).isEmpty());
            var tone = playback.sample(ms).flatMap(track::poll).orElseThrow();
            assertEquals(i == 4 ? SLAM : TAP, tone.sample());
            assertTrue(tone.gain() > gain);
            gain = tone.gain();
            assertTrue(playback.sample(ms).flatMap(track::poll).isEmpty());
        }
        assertTrue(playback.sample(620).flatMap(track::poll).isEmpty());
    }

    @Test
    public void openingSkipsMissedCardsAndHitsOnceWhenTheStarterTouches() {
        var track = new TableSounds();
        var timing = new DealTiming(28, 0, 50, 250);
        var first = new OpeningBeat(0, timing);
        assertEquals(DEAL, track.opening(first).orElseThrow().sample());
        assertTrue(track.opening(first).isEmpty());
        assertEquals(DEAL, track.opening(new OpeningBeat(420, timing)).orElseThrow().sample());
        assertTrue(track.opening(new OpeningBeat(1839, timing)).isEmpty());
        assertEquals(SLAM, track.opening(new OpeningBeat(1840, timing)).orElseThrow().sample());
        assertTrue(track.opening(new OpeningBeat(1899, timing)).isEmpty());
    }

    @Test
    public void aCompressedFlightCanCrossItsWholeImpactWindowBetweenTicks() {
        var playback = new TabletopPlayback();
        playback.receive(view, List.of(), 0);
        var after = new ColorCardsTabletop(view.tableId(), view.roundId(), Phase.PLAYING, view.piles(),
                view.hands(), Optional.of(new PublicTurn(1, false, true, 0, Optional.empty(), 200)));
        playback.receive(after, List.of(new PublicAction(List.of(number))), 0);
        var track = new TableSounds();
        assertEquals(WHIP, playback.sample(0).flatMap(track::poll).orElseThrow().sample());
        assertTrue(playback.sample(150).flatMap(track::poll).isEmpty());
        assertTrue(track.landing(199).isEmpty());
        assertTrue(playback.sample(200).isEmpty());
        assertEquals(SLAM, track.landing(200).orElseThrow().sample());
        assertTrue(track.landing(200).isEmpty());
    }

    @Test
    public void oneDrawPerBatchAndOneAccentOnlyAtTheVeryLastArrival() {
        assertEquals(List.of(DRAW), sounds(new PublicAction.Drew(1, 1)));
        for (int count = 2; count <= 12; count++) {
            var expected = new ArrayList<>(List.of(DRAW));
            expected.addAll(Collections.nCopies(count - 1, count <= 4 ? TAP : count <= 8 ? DEAL : STACK));
            expected.add(CATCH);
            assertEquals(expected, sounds(new PublicAction.Drew(1, count)));
        }
        var split = sounds(new CardEffect.PenaltyAccepted(1, 12), new PublicAction.Drew(1, 4),
                new PublicAction.Recycled(21), new PublicAction.Drew(1, 8));
        assertEquals(List.of(SNAP, DRAW, STACK, STACK, STACK, STACK, RECYCLE,
                STACK, STACK, STACK, STACK, STACK, STACK, STACK, CATCH), split);
        assertEquals(List.of(SNAP, DRAW, TAP, CATCH),
                sounds(new CardEffect.PenaltyAccepted(1, 12), new PublicAction.Drew(1, 2)));
    }

    @Test
    public void legacyBlocksKeepTheirOwnCueAndOnlyAcceptedHitsThunder() {
        assertEquals(List.of(WHIP, SLAM), sounds(shield, new CardEffect.Shielded(1, ACTIVE)));
        assertEquals(List.of(SHIELD), sounds(shield, new CardEffect.Shielded(1, ORDINARY)));
        assertEquals(List.of(SHIELD), sounds(shield, new CardEffect.Shielded(1, LIGHTNING)));
        assertEquals(List.of(THUNDER, DRAW, TAP, TAP, CATCH),
                sounds(new LightningEffect.Accepted(1, 3), new PublicAction.Drew(1, 3)));
        assertEquals(List.of(WHIP, SLAM, CLOUD, CHARGE, THUNDER, DRAW, TAP, CATCH),
                sounds(number, new LightningEffect.Passed(1, 2, true, 2),
                new LightningEffect.Checked(2, CardColor.RED, CardColor.RED, 2),
                new LightningEffect.Accepted(2, 2), new PublicAction.Drew(2, 2)));
        assertEquals(List.of(CLOUD, CHARGE, FIZZLE), sounds(new LightningEffect.Passed(1, 2, true, 2),
                new LightningEffect.Checked(2, CardColor.RED, CardColor.BLUE, 3)));
    }

    @Test
    public void aNormalDrawThenDirectLightningPenaltyHasTwoPaperSoundsInOneAction() {
        assertEquals(List.of(DRAW, CLOUD, CHARGE, THUNDER, DRAW, TAP, RECYCLE, TAP, CATCH),
                sounds(new PublicAction.Drew(1, 1),
                new LightningEffect.Passed(1, 2, true, 3), new LightningEffect.Checked(2, CardColor.RED, CardColor.RED, 3),
                new LightningEffect.Accepted(2, 3), new PublicAction.Drew(2, 1),
                new PublicAction.Recycled(15), new PublicAction.Drew(2, 2)));
    }

    @Test
    public void sameChargeUntilRevealThenMissAtHalfwayOrSingleStrikeAtAcceptance() {
        for (int power = 2; power <= 8; power++) {
            var track = new TableSounds();
            var check = new LightningEffect.Checked(1, CardColor.RED, CardColor.RED, power);
            var playback = new TabletopPlayback();
            playback.receive(view, List.of(), 0);
            playback.receive(view, List.of(new PublicAction(List.of(check, new LightningEffect.Accepted(1, power)))), 0);
            var charge = new TableSounds.Tone(CHARGE);
            assertEquals(charge, playback.sample(0).flatMap(track::poll).orElseThrow());
            assertTrue(playback.sample(250).flatMap(track::poll).isEmpty());
            assertTrue(playback.sample(499).flatMap(track::poll).isEmpty());
            var hit = playback.sample(500).flatMap(track::poll).orElseThrow();
            assertEquals(THUNDER, hit.sample());
            assertEquals(power < 5 ? .72f : power < 8 ? .87f : 1, hit.gain(), 0);
            assertTrue(playback.sample(500).flatMap(track::poll).isEmpty());
            assertTrue(playback.sample(550).flatMap(track::poll).isEmpty());
            assertTrue(playback.sample(900).isEmpty());
            var miss = new LightningEffect.Checked(1, CardColor.BLUE, CardColor.GREEN, Math.min(power + 1, 8));
            playback.receive(view, List.of(new PublicAction(List.of(miss))), 900);
            assertEquals(charge, playback.sample(900).flatMap(track::poll).orElseThrow());
            assertTrue(playback.sample(1149).flatMap(track::poll).isEmpty());
            assertEquals(FIZZLE, playback.sample(1150).flatMap(track::poll).orElseThrow().sample());
            assertTrue(playback.sample(1150).flatMap(track::poll).isEmpty());
            assertTrue(playback.sample(1399).flatMap(new TableSounds()::poll).isEmpty());
        }
    }

    @Test
    public void legacyHitStillWaitsForTheDecisionAndEmptyStockNeverMakesPaperSounds() {
        var check = new LightningEffect.Checked(1, CardColor.RED, CardColor.RED, 8);
        assertEquals(List.of(CHARGE), sounds(check));
        assertEquals(List.of(CHARGE, SHIELD), sounds(check, shield, new CardEffect.Shielded(1, LIGHTNING)));
        assertEquals(List.of(CHARGE, THUNDER), sounds(check, new LightningEffect.Accepted(1, 8)));
    }

    @Test
    public void independentTablesAndActionsEvenWhenFaceAndTickAreIdentical() {
        var a = new TableSounds();
        var b = new TableSounds();
        var playback = new TabletopPlayback();
        var play = new PublicAction(List.of(number));
        playback.receive(view, List.of(), 0, true);
        assertTrue(playback.sample(200).flatMap(a::poll).isEmpty());
        playback.receive(view, List.of(play, play), 2500);
        assertTrue(playback.sample(2600).flatMap(a::poll).isEmpty());
        for (long t : List.of(2740L, 3040L)) {
            var frame = playback.sample(t).orElseThrow();
            assertEquals(SLAM, a.poll(frame).orElseThrow().sample());
            assertEquals(SLAM, b.poll(frame).orElseThrow().sample());
            assertTrue(a.poll(frame).isEmpty());
        }
        playback.interrupt();
        playback.receive(view, List.of(play), 3200);
        assertTrue(playback.sample(3350).flatMap(a::poll).isEmpty());
    }

    @Test
    public void worldCuesUseBlockChannelAndEightBlockRange() {
        var world = ResourceLocation.tryParse("minecraft:overworld");
        var pos = new BlockPos(-10, 62, 7);
        var key = new Key(world, pos, view.tableId(), view.roundId());
        var center = Vec3.atCenterOf(pos);
        assertTrue(TabletopTracker.nearby(world, center.add(7.99, 0, 0), world, pos));
        assertFalse(TabletopTracker.nearby(world, center.add(8, 0, 0), world, pos));
        for (var cue : List.of(DRAW, PLACE, SHIELD, WHIP, TAP, SLAM, DEAL, STACK, CATCH, RECYCLE,
                RATCHET, LOCK_ZERO, LOCK_TWO, LOCK_FOUR, LOCK_EIGHT, CLOUD, CHARGE, FIZZLE, THUNDER, THUNDER_SHORT,
                REVERSE, STAMP, BLOOM, BLOOM_RED, BLOOM_YELLOW, BLOOM_BLUE, BLOOM_GREEN,
                SWIRL, TENSION, THUD, CLASP, COMPRESS, REBOUND, VAULT, SNAP)) {
            var sound = CardAudio.spatial(new TableSounds.Tone(cue), key, 1);
            assertEquals(SoundSource.BLOCKS, sound.getSource());
            assertEquals(SoundInstance.Attenuation.LINEAR, sound.getAttenuation());
            assertFalse(sound.isRelative());
            assertFalse(sound.isLooping());
            assertEquals(center, new Vec3(sound.getX(), sound.getY(), sound.getZ()));
        }
    }
}
