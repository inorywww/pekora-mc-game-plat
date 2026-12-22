package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.common.network.RoomView;
import org.junit.Test;

import java.util.UUID;

import static dev.gameplat.common.network.RoomView.Action.*;
import static org.junit.Assert.*;

public class RoomPanelTest {
    @Test
    public void hostSymbolTakesPrecedenceAndWaitingHasNoReadyCheck() {
        var player = new UUID(1, 2);
        for (boolean ready : new boolean[]{true, false}) {
            assertEquals(UiIcon.CROWN, RoomPanel.statusIcon(new RoomView.Member(player, "Host", 1, true, ready)));
            assertEquals(ready ? UiIcon.READY : UiIcon.WAITING,
                    RoomPanel.statusIcon(new RoomView.Member(player, "Guest", 2, false, ready)));
        }
    }

    @Test
    public void waitingSpectatingAndStartingNeverEnableTheButton() {
        assertFalse(RoomPanel.actionable(NONE));
        assertFalse(RoomPanel.actionable(START_ACCEPTED));
        assertTrue(RoomPanel.actionable(READY));
        assertTrue(RoomPanel.actionable(CANCEL_READY));
        assertTrue(RoomPanel.actionable(START));
    }
}
