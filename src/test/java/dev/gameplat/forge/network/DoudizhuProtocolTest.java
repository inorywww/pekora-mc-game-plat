package dev.gameplat.forge.network;

import org.junit.Test;

import static org.junit.Assert.*;

public class DoudizhuProtocolTest {
    @Test
    public void bothEndsRequireMaidPortraitAndDecisionClockSupport() {
        assertTrue(DoudizhuNetwork.Protocol.accepts("7"));
        assertFalse(DoudizhuNetwork.Protocol.accepts("8"));
        for (int version = 1; version <= 6; version++) {
            assertFalse(DoudizhuNetwork.Protocol.accepts(Integer.toString(version)));
        }
        assertFalse(DoudizhuNetwork.Protocol.accepts("ABSENT"));
    }
}
