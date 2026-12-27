package dev.gameplat.forge.network;

import org.junit.Test;

import static org.junit.Assert.*;

public class ColorCardsProtocolTest {
    @Test
    public void bothEndsRequireTheWheelBrakingStage() {
        assertTrue(ColorCardsNetwork.Protocol.accepts("23"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("24"));
        for (int version = 1; version <= 22; version++) {
            assertFalse(ColorCardsNetwork.Protocol.accepts(Integer.toString(version)));
        }
        assertFalse(ColorCardsNetwork.Protocol.accepts("ABSENT"));
    }
}
