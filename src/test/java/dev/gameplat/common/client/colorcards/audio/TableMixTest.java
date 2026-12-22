package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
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
                new PublicPiles(107, 1, CardKind.NUMBER, 7, CardColor.RED, false),
                List.of(new ColorCardsTabletop.Hand(1, 0, Optional.empty(), 7),
                        new ColorCardsTabletop.Hand(2, 2, Optional.empty(), 7)),
                Optional.of(new PublicTurn(1, false, true, 0, Optional.empty())));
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
        assertEquals(Set.of(close, west), TableMix.nearest(tables, listener));
        assertEquals(Set.of(close, east), TableMix.nearest(tables, listener.add(1, 0, 0)));
        assertEquals(1f, TableMix.gain(1, false), 0f);
        assertTrue(TableMix.gain(2, false) < TableMix.gain(1, false));
        assertTrue(TableMix.gain(2, true) < TableMix.gain(2, false));
    }

    @Test
    public void pauseExitAndSamePositionReplacementInvalidateExistingSource() {
        ClientTabletops.connect(connection);
        var original = key(0);
        show(original, ColorCardsTabletop.Phase.PLAYING);
        assertTrue(TableMix.inRange(original, WORLD, listener, null));
        assertFalse(TableMix.inRange(original, WORLD, listener, original));
        assertFalse(TableMix.inRange(original, WORLD, listener.add(8, 0, 0), null));
        show(original, ColorCardsTabletop.Phase.PAUSED);
        assertFalse(TableMix.inRange(original, WORLD, listener, null));
        var replacement = key(0);
        show(replacement, ColorCardsTabletop.Phase.PLAYING);
        assertFalse(TableMix.inRange(original, WORLD, listener, null));
        assertTrue(TableMix.inRange(replacement, WORLD, listener, null));
        ClientTabletops.receive(connection, WORLD, new TabletopUpdate(++sequence, replacement, Optional.empty()));
        assertFalse(TableMix.inRange(replacement, WORLD, listener, null));
    }
}
