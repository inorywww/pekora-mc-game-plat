package dev.gameplat.forge.network;

import org.junit.Test;

import static org.junit.Assert.*;

public class ColorCardsProtocolTest {
    @Test
    public void bothEndsRequireIndependentManagement() {
        assertTrue(ColorCardsNetwork.Protocol.accepts("21"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("22"));
        for (int version = 1; version <= 20; version++) {
            assertFalse(ColorCardsNetwork.Protocol.accepts(Integer.toString(version)));
        }
        assertFalse(ColorCardsNetwork.Protocol.accepts("ABSENT"));
    }
}
