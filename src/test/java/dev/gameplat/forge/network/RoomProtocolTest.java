package dev.gameplat.forge.network;

import org.junit.Test;

import static org.junit.Assert.*;

public class RoomProtocolTest {
    @Test
    public void bothEndsRequireEightSeatSupport() {
        assertTrue(RoomNetwork.Protocol.accepts("9"));
        assertFalse(RoomNetwork.Protocol.accepts("10"));
        for (int version = 1; version <= 8; version++) {
            assertFalse(RoomNetwork.Protocol.accepts(Integer.toString(version)));
        }
        assertFalse(RoomNetwork.Protocol.accepts("ABSENT"));
    }
}
