package dev.gameplat.common.world.room;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.world.room.WatchTarget.Action.*;
import static org.junit.Assert.*;

public class WatchTargetTest {
    private final UUID table = UUID.randomUUID();
    private final Optional<UUID> round = Optional.of(UUID.randomUUID());
    private final WatchTarget target = new WatchTarget(table, round);

    @Test public void toggleSwitchAndReturnTakePrecedence() {
        assertEquals(OPEN, target.click(null, false));
        assertEquals(STOP, target.click(target, false));
        assertEquals(RETURN, target.click(target, true));
        assertEquals(OPEN, target.click(new WatchTarget(UUID.randomUUID(), round), false));
        var room = new WatchTarget(table, Optional.empty());
        assertEquals(OPEN, room.click(room, false));
        assertFalse(room.matches(table, round, true));
    }

    @Test public void onlySameRoundCanFinish() {
        assertTrue(target.matches(table, round, true));
        assertTrue(target.matches(table, round, false));
        assertFalse(target.matches(table, Optional.empty(), false));
        assertFalse(target.matches(table, Optional.of(UUID.randomUUID()), true));
        assertFalse(target.matches(UUID.randomUUID(), round, true));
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
