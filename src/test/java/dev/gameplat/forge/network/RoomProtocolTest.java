package dev.gameplat.forge.network;

import org.junit.Test;

import static org.junit.Assert.*;

public class RoomProtocolTest {
    @Test
    public void bothEndsRequireExplicitMaidIdentity() {
        assertTrue(RoomNetwork.Protocol.accepts("8"));
        assertFalse(RoomNetwork.Protocol.accepts("9"));
        for (int version = 1; version <= 7; version++) {
            assertFalse(RoomNetwork.Protocol.accepts(Integer.toString(version)));
        }
        assertFalse(RoomNetwork.Protocol.accepts("ABSENT"));
    }
}
