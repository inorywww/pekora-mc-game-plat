package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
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
import java.util.stream.Collectors;

import static org.junit.Assert.*;

public class MultiTableAudioTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private final Connection connection = new Connection(PacketFlow.CLIENTBOUND);
    private final TableMix mix = new TableMix();
    private long sequence;

    private static Key key(int x) {
        return new Key(WORLD, new BlockPos(x, 70, 0), UUID.randomUUID(), UUID.randomUUID());
    }

    private void spin(Key key, Phase phase) {
        // 三桌的席位、局内回合号和进度完全相同，必须按桌分别消费过格声。
        var wheel = new PublicWheel(1, 0, 1, PublicWheel.Stage.SPIN, 600, -1, 0, CardColor.NONE);
        var turn = new PublicTurn(0, false, true, 0, Optional.empty(), wheel.durationMillis(), Optional.of(wheel));
        var board = new ColorCardsTabletop(key.tableId(), key.roundId(), phase,
                new PublicPiles(110, 1, CardKind.WHEEL, -1, CardColor.NONE, false),
                List.of(new Hand(0, 0, Optional.empty(), 6), new Hand(1, 2, Optional.empty(), 7)), Optional.of(turn));
        ClientTabletops.receive(connection, WORLD, new TabletopUpdate(++sequence, key, Optional.of(board)));
    }

    @After
    public void reset() {
        ClientTabletops.disconnect();
    }

    @Test
    public void switchingFromLocalToNearestDoesNotReplayThePreviouslyExcludedTable() {
        ClientTabletops.connect(connection);
        var home = key(-6);
        var middle = key(0);
        var east = key(6);
        var listener = Vec3.atCenterOf(middle.center()).add(1, 0, 0);
        for (var key : List.of(home, middle, east)) spin(key, Phase.PLAYING);

        // 先取收包进度，再跳至段尾。不会因测试机运行速度不同而错过过格。
        assertTrue(mix.sample(WORLD, 0).isEmpty());
        long end = Long.MAX_VALUE / 2;
        var beats = mix.sample(WORLD, end);
        assertEquals(3, beats.size());
        assertTrue(beats.values().stream().allMatch(t -> t.sample() == CardCue.RATCHET));
        var keys = beats.keySet().stream().map(TableMix.Voice::key).collect(Collectors.toSet());
        assertEquals(Set.of(home, middle), TableMix.nearest(keys, listener, home));
        assertEquals(Set.of(middle, east), TableMix.nearest(keys, listener, null));
        assertTrue(mix.sample(WORLD, end + 50).isEmpty());
    }

    @Test
    public void pauseAndReplacementCancelOnlyTheirOwnSources() {
        ClientTabletops.connect(connection);
        var west = key(-6);
        var middle = key(0);
        var east = key(6);
        for (var key : List.of(west, middle, east)) spin(key, Phase.PLAYING);
        assertTrue(mix.sample(WORLD, 0).isEmpty());

        spin(west, Phase.PAUSED);
        var replacement = key(0);
        spin(replacement, Phase.PLAYING);
        ClientTabletops.receive(connection, WORLD, new TabletopUpdate(++sequence, middle, Optional.empty()));
        var listener = Vec3.atCenterOf(middle.center());
        assertFalse(TableMix.inRange(middle, WORLD, listener));
        assertFalse(TableMix.inRange(west, WORLD, listener));
        assertTrue(TableMix.inRange(replacement, WORLD, listener));
        // 新桌从段尾建立基线，不能继承被拆桌的过格声。未动过的东桌仍能响一次。
        long end = Long.MAX_VALUE / 2;
        var beats = mix.sample(WORLD, end);
        assertEquals(Set.of(new TableMix.Voice(east, false)), beats.keySet());
        assertEquals(CardCue.RATCHET, beats.values().iterator().next().sample());
        assertTrue(mix.sample(WORLD, end + 50).isEmpty());
    }
}
