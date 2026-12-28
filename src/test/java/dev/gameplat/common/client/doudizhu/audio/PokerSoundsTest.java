package dev.gameplat.common.client.doudizhu.audio;

import dev.gameplat.common.client.doudizhu.PokerMotion;
import dev.gameplat.common.client.doudizhu.PokerMotion.Kind;
import dev.gameplat.common.client.doudizhu.animation.TableAnimation;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.RoundTiming;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.common.client.doudizhu.audio.PokerCue.*;
import static dev.gameplat.common.client.doudizhu.audio.PokerSounds.personal;
import static org.junit.Assert.*;

public class PokerSoundsTest {
    private static final String PLANE = "clubs_3 hearts_3 spades_3 clubs_4 hearts_4 spades_4";
    private static final String QUAD = "clubs_5 spades_5 hearts_5 diamonds_5";
    private static final String JOKERS = "big_joker small_joker";
    private static final long START = 8352;

    private static PokerSounds play(String cards, Spring spring, int ms) {
        var hand = Arrays.stream(cards.split(" ")).map(PokerCard::fromId).toList();
        return new PokerSounds(new PokerMotion(Kind.PLAY, 2, hand, spring, START, ms));
    }

    @Test
    public void dealSoundsOncePerBatchAndNeverCatchesUpSkippedBatches() {
        var deal = new PokerMotion(Kind.DEAL, -1, List.of(), Spring.NONE, START, RoundTiming.DEAL_MS);
        var timeline = new PokerSounds(deal);
        assertTrue(timeline.continueWith(deal));
        int[] offsets = {400, 760, 1120, 1480};
        assertEquals(offsets.length, TableAnimation.DEAL.batches());
        for (int i = 0; i < offsets.length; i++) {
            long at = START + offsets[i];
            assertTrue(timeline.poll(at - 1).isEmpty());
            assertEquals(0f, TableAnimation.sample(Optional.of(deal), at).batch(i), 0f);
            assertEquals(DRAW, timeline.poll(at).orElseThrow());
            assertTrue(TableAnimation.sample(Optional.of(deal), at + 1).batch(i) > 0);
            assertTrue(timeline.poll(at + 1).isEmpty());
        }
        assertTrue(timeline.poll(START + deal.duration()).isEmpty());
        var interrupted = new PokerSounds(deal);
        assertEquals(DRAW, interrupted.poll(START + 400).orElseThrow());
        assertTrue(interrupted.continueWith(deal));
        assertTrue(interrupted.poll(START + 401).isEmpty());
        assertTrue(interrupted.continueWith(null));
        assertTrue(interrupted.poll(START + 760).isEmpty());
        assertFalse(interrupted.continueWith(deal));
        var stalled = new PokerSounds(deal);
        assertEquals(DRAW, stalled.poll(START + 1520).orElseThrow());
        assertTrue(stalled.poll(START + 1521).isEmpty());
        assertTrue(new PokerSounds(deal).poll(START + deal.duration() - 10).isEmpty());
        assertTrue(new PokerSounds(deal).poll(START + deal.duration()).isEmpty());
    }

    @Test
    public void combosReplacePlacementOnceAndPassingOrClearingStaysSilent() {
        for (String hand : List.of("hearts_3", "hearts_3 clubs_4 clubs_5 clubs_6 diamonds_7",
                QUAD + " hearts_3 hearts_4")) {
            var sound = play(hand, Spring.NONE, 1000);
            assertEquals(PLACE, sound.poll(START + 120).orElseThrow());
            assertTrue(sound.poll(START + 160).isEmpty());
        }
        for (String hand : List.of(PLANE, PLANE + " clubs_7 clubs_9",
                PLANE + " clubs_6 hearts_6 clubs_7 hearts_7")) {
            var sound = play(hand, Spring.NONE, 1000);
            assertTrue(sound.poll(START + 120).isEmpty());
            assertTrue(sound.poll(START + 209).isEmpty());
            assertEquals(AIRPLANE, sound.poll(START + 210).orElseThrow());
            assertTrue(sound.poll(START + 211).isEmpty());
        }
        var reveal = new PokerSounds(new PokerMotion(Kind.REVEAL, 2, PokerCard.deck().subList(0, 3),
                Spring.NONE, START, 3000));
        for (int i = 0; i <= 3000; i += 50) assertTrue(reveal.poll(START + i).isEmpty());
        for (var kind : List.of(Kind.PLAY, Kind.CLEAR, Kind.BID, Kind.LANDLORD, Kind.DOUBLES)) {
            var sound = new PokerSounds(new PokerMotion(kind, 2, List.of(), Spring.NONE, START, 2000));
            for (int i = 0; i < 2000; i += 50) assertTrue(sound.poll(START + i).isEmpty());
        }
    }

    @Test
    public void finishingBombAndSpringHaveSeparateBeatsWithoutAnExtraPlacement() {
        for (var special : List.of(Spring.SPRING, Spring.COUNTER_SPRING)) {
            for (var hand : Map.of(QUAD, BOMB, JOKERS, ROCKET).entrySet()) {
                var sound = play(hand.getKey(), special, 1500);
                assertTrue(sound.poll(START + 150).isEmpty());
                assertEquals(SPRING, sound.poll(START + 375).orElseThrow());
                assertTrue(sound.poll(START + 405).isEmpty());
                assertEquals(hand.getValue(), sound.poll(START + 685).orElseThrow());
                assertTrue(sound.poll(START + 710).isEmpty());
            }
            var plain = play("clubs_5", special, 1500);
            assertEquals(PLACE, plain.poll(START + 106).orElseThrow());
            assertEquals(SPRING, plain.poll(START + 375).orElseThrow());
            var airplane = play(PLANE, special, 1500);
            assertTrue(airplane.poll(START + 140).isEmpty());
            assertEquals(AIRPLANE, airplane.poll(START + 390).orElseThrow());
            assertEquals(SPRING, airplane.poll(START + 440).orElseThrow());
        }
        var rocket = play(JOKERS, Spring.NONE, 2500);
        assertTrue(rocket.poll(START + 675).isEmpty());
        assertEquals(ROCKET, rocket.poll(START + 1125).orElseThrow());
    }

    @Test
    public void missingOrMutedSoundsAreConsumedAndNeverReplayed() {
        for (var cue : PokerCue.values()) {
            assertFalse(cue.enabled(0, 1, id -> true));
            assertFalse(cue.enabled(1, 0, id -> true));
            assertFalse(cue.enabled(1, 1, id -> false));
            assertTrue(cue.enabled(.1f, .1f, cue.id::equals));
        }
        var bomb = play(QUAD, Spring.NONE, 2000);
        assertTrue(bomb.poll(START + 839).isEmpty());
        assertFalse(bomb.poll(START + 840).orElseThrow().enabled(0, 1, id -> true));
        assertTrue(bomb.poll(START + 850).isEmpty());
    }

    private static DoudizhuView view(int self, long round, long window, int seconds, int count, boolean acting) {
        var opponent = new DoudizhuBoard.Seat(2, 3, "C", count, false, false, 1, "", List.of(), false, "SEATED");
        boolean finished = count == 0;
        var board = new DoudizhuBoard(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(0, 3), new UUID(0, round), finished ? "SETTLED" : "FOLLOW", seconds < 0,
                Math.max(0, seconds), 0, 0, 1, 0, List.of(), List.of(), List.of(opponent));
        return new DoudizhuView(board, self, List.of(), acting ? Set.of(Action.PLAY) : Set.of(),
                window, 0, false, false, false, List.of(), finished
                ? Optional.of(new DoudizhuView.Result(Map.of(0, -2, 1, 1, 2, 1), 1, false, Spring.NONE))
                : Optional.empty());
    }

    @Test
    public void onlyTheActingPlayerGetsAnOpeningAndOneFiveSecondWarning() {
        var waiting = view(0, 1, 1, 8, 3, false);
        var active = view(0, 1, 2, 40, 3, true);
        var refreshed = view(0, 1, 3, 6, 3, true);
        var low = view(0, 1, 4, 5, 3, true);
        assertEquals(TURN, personal(waiting, active).orElseThrow());
        assertTrue(personal(active, refreshed).isEmpty());
        assertEquals(WARNING, personal(refreshed, low).orElseThrow());
        assertTrue(personal(low, low).isEmpty());
        assertTrue(personal(low, view(0, 1, 5, 3, 3, true)).isEmpty());
        assertTrue(personal(waiting, view(0, 1, 1, 5, 3, false)).isEmpty());
        assertTrue(personal(active, view(0, 1, 2, 0, 3, false)).isEmpty());
    }

    @Test
    public void entryRevocationPauseSeatOrRoundChangeNeverRestoresOldCues() {
        var active = view(0, 1, 1, 8, 3, true);
        assertTrue(personal(active, null).isEmpty());
        assertTrue(personal(null, active).isEmpty());
        assertTrue(personal(active, view(0, 2, 2, 5, 1, true)).isEmpty());
        assertTrue(personal(active, view(1, 1, 2, 5, 1, true)).isEmpty());
        assertTrue(personal(view(-1, 1, 0, 8, 3, false), active).isEmpty());
        assertTrue(personal(view(0, 1, 1, -1, 3, false), active).isEmpty());
        assertTrue(personal(active, view(0, 1, 1, -1, 1, false)).isEmpty());
        assertTrue(personal(view(-1, 1, 0, 8, 3, false), view(-1, 1, 0, 8, 1, false)).isEmpty());
    }

    @Test
    public void lastCardAndWinnerOrLoserOnlySoundOnTheTransition() {
        for (int self : List.of(0, 1)) {
            var two = view(self, 1, 11, 6, 2, false);
            var one = view(self, 1, 12, 0, 1, false);
            var end = view(self, 1, 13, 0, 0, false);
            assertEquals(ANNOUNCE, personal(two, one).orElseThrow());
            assertTrue(personal(one, one).isEmpty());
            assertEquals(self == 0 ? END : WIN, personal(one, end).orElseThrow());
            assertTrue(personal(end, end).isEmpty());
            assertTrue(personal(null, end).isEmpty());
        }
    }
}
