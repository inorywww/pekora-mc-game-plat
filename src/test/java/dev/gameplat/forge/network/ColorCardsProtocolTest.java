package dev.gameplat.forge.network;

import org.junit.Test;

import static org.junit.Assert.*;

public class ColorCardsProtocolTest {
    @Test
    public void bothEndsRequireSameWheelTiming() {
        assertTrue(ColorCardsNetwork.Protocol.accepts("18"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("19"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("17"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("16"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("15"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("14"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("13"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("12"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("11"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("10"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("9"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("8"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("7"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("6"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("5"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("4"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("ABSENT"));
    }
}
