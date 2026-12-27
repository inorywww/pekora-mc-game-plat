package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

public class TableMixTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private final Connection connection = new Connection(PacketFlow.CLIENTBOUND);
    private final Vec3 listener = Vec3.atCenterOf(BlockPos.ZERO);
    private long sequence;

    private Key key(int x) {
        return new Key(WORLD, new BlockPos(x, 0, 0), UUID.randomUUID(), UUID.randomUUID());
    }

    private void show(Key key, ColorCardsTabletop.Phase phase) {
        var view = new ColorCardsTabletop(key.tableId(), key.roundId(), phase,
                new PublicPiles(2, 106, CardKind.NUMBER, 7, CardColor.RED, false),
                List.of(new ColorCardsTabletop.Hand(1, 0, Optional.empty(), 7),
                        new ColorCardsTabletop.Hand(2, 2, Optional.empty(), 7)),
                phase == ColorCardsTabletop.Phase.SETTLED ? Optional.empty()
                        : Optional.of(new PublicTurn(1, false, true, 0, Optional.empty())));
        ClientTabletops.receive(connection, WORLD, new TabletopUpdate(++sequence, key, Optional.of(view)));
    }

    @After
    public void disconnect() {
        ClientTabletops.disconnect();
    }

    @Test
    public void keepsNearestTwoWithStableTieBreakAndSpaceForPrompts() {
        var close = key(1);
        var west = key(-5);
        var east = key(5);
        var tables = Set.of(close, east, west);
        assertEquals(Set.of(close, west), TableMix.nearest(tables, listener, null));
        assertEquals(Set.of(close, east), TableMix.nearest(tables, listener.add(1, 0, 0), null));
        assertEquals(Set.of(close, east), TableMix.nearest(tables, listener, east));
        var paper = TableMix.Voice.of(close, new TableSounds.Tone(CardCue.DRAW));
        var place = TableMix.Voice.of(close, new TableSounds.Tone(CardCue.SLAM));
        assertNotEquals(paper, place);
        for (var effect : List.of(CardCue.RATCHET, CardCue.LOCK_ZERO, CardCue.LOCK_TWO, CardCue.LOCK_FOUR,
                CardCue.LOCK_EIGHT, CardCue.CHARGE, CardCue.FIZZLE, CardCue.THUNDER, CardCue.THUNDER_SHORT)) {
            assertEquals(place, TableMix.Voice.of(close, new TableSounds.Tone(effect)));
        }
        assertEquals(paper, TableMix.Voice.of(close, new TableSounds.Tone(CardCue.CLOUD)));
        assertEquals(place, TableMix.Voice.of(close, new TableSounds.Tone(CardCue.CATCH)));
        assertEquals(place, TableMix.Voice.of(close, new TableSounds.Tone(CardCue.RECYCLE)));
        assertEquals(place, TableMix.Voice.of(close, new TableSounds.Tone(CardCue.SWIRL)));
        assertEquals(place, TableMix.Voice.of(close, new TableSounds.Tone(CardCue.STAMP)));
        assertEquals(paper, TableMix.Voice.of(close, new TableSounds.Tone(CardCue.REVERSE)));
        for (var effect : List.of(CardCue.BLOOM, CardCue.BLOOM_RED, CardCue.BLOOM_YELLOW,
                CardCue.BLOOM_BLUE, CardCue.BLOOM_GREEN)) {
            assertEquals(paper, TableMix.Voice.of(close, new TableSounds.Tone(effect)));
        }
        for (var effect : List.of(CardCue.THUD, CardCue.CLASP, CardCue.REBOUND, CardCue.VAULT)) {
            assertEquals(place, TableMix.Voice.of(close, new TableSounds.Tone(effect)));
        }
        for (var effect : List.of(CardCue.TENSION, CardCue.COMPRESS, CardCue.SNAP)) {
            assertEquals(paper, TableMix.Voice.of(close, new TableSounds.Tone(effect)));
        }
        assertEquals(1f, TableMix.gain(1, false), 0f);
        assertTrue(TableMix.gain(2, false) < TableMix.gain(1, false));
        assertTrue(TableMix.gain(2, true) < TableMix.gain(2, false));
    }

    @Test
    public void pauseExitAndSamePositionReplacementInvalidateExistingSource() {
        ClientTabletops.connect(connection);
        var original = key(0);
        show(original, ColorCardsTabletop.Phase.PLAYING);
        assertTrue(TableMix.inRange(original, WORLD, listener));
        assertFalse(TableMix.inRange(original, WORLD, listener.add(8, 0, 0)));
        show(original, ColorCardsTabletop.Phase.SETTLED);
        assertTrue(TableMix.inRange(original, WORLD, listener));
        show(original, ColorCardsTabletop.Phase.PAUSED);
        assertFalse(TableMix.inRange(original, WORLD, listener));
        var replacement = key(0);
        show(replacement, ColorCardsTabletop.Phase.PLAYING);
        assertFalse(TableMix.inRange(original, WORLD, listener));
        assertTrue(TableMix.inRange(replacement, WORLD, listener));
        ClientTabletops.receive(connection, WORLD, new TabletopUpdate(++sequence, replacement, Optional.empty()));
        assertFalse(TableMix.inRange(replacement, WORLD, listener));
    }

    private List<Long> compressed(Key key, boolean nextDraw) {
        show(key, ColorCardsTabletop.Phase.PLAYING);
        var view = new ColorCardsTabletop(key.tableId(), key.roundId(), ColorCardsTabletop.Phase.PLAYING,
                new PublicPiles(nextDraw ? 98 : 99, 1, CardKind.NUMBER, 7, CardColor.RED, false),
                List.of(new ColorCardsTabletop.Hand(1, 0, Optional.empty(), 15),
                        new ColorCardsTabletop.Hand(2, 2, Optional.empty(), nextDraw ? 8 : 7)),
                Optional.of(new PublicTurn(1, false, true, 0, Optional.empty(), 1200)));
        var action = new PublicAction(List.of(new CardEffect.PenaltyAccepted(1, 8), new PublicAction.Drew(1, 2),
                new PublicAction.Recycled(105), new PublicAction.Drew(1, 6)));
        var actions = nextDraw ? List.of(action, new PublicAction(List.of(new PublicAction.Drew(2, 1)))) : List.of(action);
        ClientTabletops.receive(connection, WORLD, new TabletopUpdate(++sequence, key, Optional.of(view), actions));
        return ClientTabletops.landings(WORLD, key.center()).orElseThrow().forSeat(1, 15);
    }

    @Test
    public void compressedDrawKeepsBothVoicesAtRecycleAndFinishesOnTheExactLastLanding() {
        ClientTabletops.connect(connection);
        var mix = new TableMix();
        var key = key(0);
        var times = compressed(key, true);
        var paper = new TableMix.Voice(key, true);
        assertEquals(CardCue.DEAL, mix.sample(WORLD, times.get(0)).get(paper).sample());
        var middle = mix.sample(WORLD, times.get(1));
        assertEquals(CardCue.DEAL, middle.get(paper).sample());
        assertEquals(CardCue.RECYCLE, middle.get(new TableMix.Voice(key, false)).sample());
        assertEquals(CardCue.DEAL, mix.sample(WORLD, times.get(7) - 1).get(paper).sample());
        var end = mix.sample(WORLD, times.get(7));
        assertEquals(CardCue.CATCH, end.get(new TableMix.Voice(key, false)).sample());
        assertEquals(CardCue.DRAW, end.get(paper).sample());
        assertTrue(mix.sample(WORLD, times.get(7)).isEmpty());
    }

    @Test
    public void largeFrameGapsAndInterruptedTimelinesDoNotReplayThePendingAccent() {
        ClientTabletops.connect(connection);
        var mix = new TableMix();
        var key = key(0);
        long end = compressed(key, false).get(7);
        assertFalse(mix.sample(WORLD, end - 1).isEmpty());
        assertTrue(mix.sample(WORLD, end + 200).isEmpty());

        end = compressed(key, false).get(7);
        assertFalse(mix.sample(WORLD, end - 1).isEmpty());
        sequence++; // 缺失另一个桌的更新也应使旧时间线失效。
        show(key(2), ColorCardsTabletop.Phase.PLAYING);
        assertTrue(mix.sample(WORLD, end).isEmpty());
    }
}
