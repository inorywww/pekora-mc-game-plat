package dev.gameplat.common.client.colorcards.audio;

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

    private List<CardCue> sounds(PublicAction.Event... events) {
        var playback = new TabletopPlayback();
        playback.receive(view, List.of(), 0);
        playback.receive(view, List.of(new PublicAction(List.of(events))), 0);
        var track = new TableSounds();
        var out = new ArrayList<CardCue>();
        for (int ms = 0; ms <= 3000; ms += 50) {
            playback.sample(ms).flatMap(track::poll).map(TableSounds.Tone::sample).ifPresent(out::add);
            assertTrue(playback.sample(ms).flatMap(track::poll).isEmpty());
        }
        return out;
    }

    @Test
    public void onePaperSoundPerOperationEvenWithRecycleOrManyCards() {
        assertEquals(List.of(PLACE), sounds(number, number, number));
        assertEquals(List.of(PLACE), sounds(new PublicAction.Played(1, CardColor.BLUE, CardKind.CLEAR_COLOR, -1),
                new PublicAction.Cleared(1, 5)));
        assertEquals(List.of(DRAW), sounds(new CardEffect.PenaltyAccepted(1, 12), new PublicAction.Drew(1, 4),
                new PublicAction.Recycled(21), new PublicAction.Drew(1, 8)));
        assertTrue(sounds(number, new PublicAction.RoundEnded(OptionalInt.of(1))).isEmpty());
        assertTrue(sounds(new PublicAction.Played(1, CardColor.NONE, CardKind.WHEEL, -1),
                new PublicAction.RoundEnded(OptionalInt.of(1))).isEmpty());
    }

    @Test
    public void onlyActualHitsAndBlocksMakeSpecialSounds() {
        assertEquals(List.of(PLACE), sounds(shield, new CardEffect.Shielded(1, ACTIVE)));
        assertEquals(List.of(SHIELD), sounds(shield, new CardEffect.Shielded(1, ORDINARY)));
        assertEquals(List.of(SHIELD), sounds(shield, new CardEffect.Shielded(1, LIGHTNING)));
        assertEquals(List.of(SODA, DRAW), sounds(new LightningEffect.Accepted(1, 3), new PublicAction.Drew(1, 3)));
        assertEquals(List.of(PLACE, SODA, DRAW), sounds(number, new LightningEffect.Passed(1, 2, true, 2),
                new LightningEffect.Checked(2, CardColor.RED, CardColor.RED, 2),
                new LightningEffect.Accepted(2, 2), new PublicAction.Drew(2, 2)));
        assertTrue(sounds(new LightningEffect.Passed(1, 2, true, 2),
                new LightningEffect.Checked(2, CardColor.RED, CardColor.BLUE, 3)).isEmpty());
    }

    @Test
    public void aNormalDrawThenDirectSodaPenaltyHasTwoPaperSoundsInOneAction() {
        assertEquals(List.of(DRAW, SODA, DRAW), sounds(new PublicAction.Drew(1, 1),
                new LightningEffect.Passed(1, 2, true, 3), new LightningEffect.Checked(2, CardColor.RED, CardColor.RED, 3),
                new LightningEffect.Accepted(2, 3), new PublicAction.Drew(2, 1),
                new PublicAction.Recycled(15), new PublicAction.Drew(2, 2)));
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
        for (long t : List.of(2650L, 2950L)) {
            var frame = playback.sample(t).orElseThrow();
            assertEquals(PLACE, a.poll(frame).orElseThrow().sample());
            assertEquals(PLACE, b.poll(frame).orElseThrow().sample());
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
        for (var cue : List.of(DRAW, PLACE, SODA, SHIELD)) {
            var sound = CardAudio.spatial(new TableSounds.Tone(cue), key, 1);
            assertEquals(SoundSource.BLOCKS, sound.getSource());
            assertEquals(SoundInstance.Attenuation.LINEAR, sound.getAttenuation());
            assertFalse(sound.isRelative());
            assertFalse(sound.isLooping());
            assertEquals(center, new Vec3(sound.getX(), sound.getY(), sound.getZ()));
        }
    }
}
