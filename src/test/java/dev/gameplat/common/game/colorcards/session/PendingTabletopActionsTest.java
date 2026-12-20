package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import org.junit.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class PendingTabletopActionsTest {
    @Test
    public void overflowDropsEntireTickAndNextTickStartsFresh() {
        var pending = new PendingTabletopActions();
        var draw = new PublicAction(List.of(new Drew(8, 1)));
        for (int i = 0; i < 34; i++) pending.add(draw);
        assertTrue(pending.drain().isEmpty());
        pending.add(new PublicAction(Collections.nCopies(512, new Drew(8, 1))));
        pending.add(draw);
        pending.add(draw);
        assertTrue(pending.drain().isEmpty());
        pending.add(draw);
        assertEquals(List.of(draw), pending.drain());
    }
}
