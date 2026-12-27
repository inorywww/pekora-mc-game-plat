package dev.gameplat.forge.network;

import org.junit.Test;

import static org.junit.Assert.*;

public class ColorCardsProtocolTest {
    @Test
    public void bothEndsRequireSkipConfirmation() {
        assertTrue(ColorCardsNetwork.Protocol.accepts("24"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("25"));
        for (int version = 1; version <= 23; version++) {
            assertFalse(ColorCardsNetwork.Protocol.accepts(Integer.toString(version)));
        }
        assertFalse(ColorCardsNetwork.Protocol.accepts("ABSENT"));
    }
}
