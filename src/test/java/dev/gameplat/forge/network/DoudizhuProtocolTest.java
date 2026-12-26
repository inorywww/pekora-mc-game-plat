package dev.gameplat.forge.network;

import org.junit.Test;

import static org.junit.Assert.*;

public class DoudizhuProtocolTest {
    @Test
    public void bothEndsRequireMaidReplacementSupport() {
        assertTrue(DoudizhuNetwork.Protocol.accepts("5"));
        assertFalse(DoudizhuNetwork.Protocol.accepts("6"));
        for (int version = 1; version <= 4; version++) {
            assertFalse(DoudizhuNetwork.Protocol.accepts(Integer.toString(version)));
        }
        assertFalse(DoudizhuNetwork.Protocol.accepts("ABSENT"));
    }
}
