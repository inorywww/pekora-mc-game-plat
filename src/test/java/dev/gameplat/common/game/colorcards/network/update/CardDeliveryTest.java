package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.game.colorcards.network.request.CardRefresh;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.Test;

import java.util.Optional;

import static dev.gameplat.common.game.colorcards.network.update.CardDelivery.Result.*;
import static dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel.*;
import static org.junit.Assert.*;

public class CardDeliveryTest {
    @Test
    public void refreshCannotCarryAnActionAndReplyCannotForceOpen() {
        assertThrows(IllegalArgumentException.class, () -> new CardRefresh(0));
        var empty = new ColorCardsUpdate(Optional.empty(), CLOSE);
        assertThrows(IllegalArgumentException.class, () -> new CardDelivery(0, 0, UPDATE, empty));
        assertThrows(IllegalArgumentException.class, () -> new CardDelivery(1, 4, UPDATE, empty));
        assertThrows(IllegalArgumentException.class, () -> new CardDelivery(1, 0, ACCEPTED, empty));
        assertThrows(IllegalArgumentException.class, () -> new CardDelivery(1, 4, REFRESHED,
                new ColorCardsUpdate(Optional.empty(), OPEN)));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new CardRefresh(7).encode(buf);
            buf.writeByte(1);
            assertThrows(IllegalArgumentException.class, () -> CardRefresh.decode(buf));
        } finally {
            buf.release();
        }
    }

    @Test
    public void revokedSubscriptionCarriesNoPrivatePayload() {
        var reply = new CardDelivery(12, 3, REFRESHED, new ColorCardsUpdate(Optional.empty(), CLOSE));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            reply.encode(buf);
            assertEquals(4, buf.readableBytes());
            assertEquals(reply, CardDelivery.decode(buf));
            buf.clear();
            reply.encode(buf);
            buf.writeByte(1);
            assertThrows(IllegalArgumentException.class, () -> CardDelivery.decode(buf));
        } finally {
            buf.release();
        }
    }
}
