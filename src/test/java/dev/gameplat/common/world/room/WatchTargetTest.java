package dev.gameplat.common.world.room;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

public class WatchTargetTest {
    private final UUID table = UUID.randomUUID();

    @Test public void repeatedInspectionOnlyKeepsTheSameWaitingRoomUntilTheGameStarts() {
        var target = new WatchTarget(table);
        assertTrue(target.canWatch(ColorCards.GAME));
        assertTrue(target.canWatch(Doudizhu.GAME));
        assertEquals(target, new WatchTarget(table));
        assertTrue(target.matches(table, false));
        assertFalse(target.matches(table, true));
        assertFalse(target.matches(UUID.randomUUID(), false));
    }

    @Test public void centerDistanceAndRemovalRevokeWatch() {
        var center = new BlockPos(5, 63, -3);
        var here = Vec3.atCenterOf(center);
        assertTrue(WatchTarget.inRange(true, true, center, here.add(7.999, 0, 0)));
        assertFalse(WatchTarget.inRange(true, true, center, here.add(0, 0, -8)));
        assertFalse(WatchTarget.inRange(false, true, center, here));
        assertFalse(WatchTarget.inRange(true, false, center, here));
    }
}
