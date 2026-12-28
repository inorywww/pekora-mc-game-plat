package dev.gameplat.forge.network;

import org.junit.Test;

import static org.junit.Assert.*;

public class HoldemProtocolTest {
    @Test
    public void requiresMatchingHoldemChannelOnBothEnds() {
        assertTrue(HoldemNetwork.Protocol.accepts("5"));
        for (String unsupported : new String[]{null, "", "ABSENT", "0", "1", "2", "3", "4", "7", "9"}) {
            assertFalse(HoldemNetwork.Protocol.accepts(unsupported));
        }
    }
}
