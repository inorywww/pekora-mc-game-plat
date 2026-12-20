package dev.gameplat.forge.network;

import org.junit.Test;

import static org.junit.Assert.*;

public class ColorCardsProtocolTest {
    @Test
    public void bothEndsRequirePublicTabletopProtocol() {
        assertTrue(ColorCardsNetwork.Protocol.accepts("9"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("8"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("7"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("6"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("5"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("4"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("ABSENT"));
    }
}
