package dev.gameplat.forge.network;

import org.junit.Test;

import static org.junit.Assert.*;

public class ColorCardsProtocolTest {
    @Test
    public void bothEndsRequireMaidReplacementSupport() {
        assertTrue(ColorCardsNetwork.Protocol.accepts("20"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("21"));
        for (int version = 1; version <= 19; version++) {
            assertFalse(ColorCardsNetwork.Protocol.accepts(Integer.toString(version)));
        }
        assertFalse(ColorCardsNetwork.Protocol.accepts("ABSENT"));
    }
}
