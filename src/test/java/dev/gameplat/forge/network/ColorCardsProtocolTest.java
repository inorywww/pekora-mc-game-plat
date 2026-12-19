package dev.gameplat.forge.network;

import org.junit.Test;

import static org.junit.Assert.*;

public class ColorCardsProtocolTest {
    @Test
    public void bothEndsRequireImmediateDrawProtocol() {
        assertTrue(ColorCardsNetwork.Protocol.accepts("5"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("4"));
        assertFalse(ColorCardsNetwork.Protocol.accepts("ABSENT"));
    }
}
