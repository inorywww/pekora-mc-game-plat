package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.event.CardEffect.*;
import dev.gameplat.engine.games.colorcards.event.LightningEffect.*;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class PublicActionCodecTest {
    private static final TabletopUpdate.Key KEY = new TabletopUpdate.Key(
            ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, new UUID(1, 2), new UUID(3, 4));
    private final FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

    @After
    public void release() {
        buf.release();
    }

    @Test
    public void preservesRequestBoundariesAndLogicalSeatsAcrossEffects() {
        roundTrip(packet(false, List.of(
                action(new Played(20, RED, NUMBER, 7), new Played(20, GREEN, NUMBER, 7)),
                action(new Played(10, NONE, WILD_DRAW_FOUR, -1), new ColorChosen(10, BLUE),
                        new PenaltySent(10, 20, WILD_DRAW_FOUR, 4)),
                action(new Reversed(20, 10, false, true), new PenaltyAccepted(10, 4),
                        new Recycled(18), new Drew(10, 4)),
                action(new Skipped(10, 20), new BonusGranted(10), new Shielded(10, ShieldUse.ACTIVE)),
                action(new TurnPassed(10, true), new TurnPassed(20, false)),
                action(new Passed(10, 20, true, 3), new Checked(20, BLUE, BLUE, 3),
                        new Accepted(20, 3), new Drew(20, 3), new Shielded(20, ShieldUse.ORDINARY)),
                action(new Shielded(10, ShieldUse.LIGHTNING)))));
    }

    @Test
    public void publicBytesContainOnlyFaceAndCountsForClearAndDraw() {
        int start = batchStart();
        var update = packet(false, List.of(
                action(new Played(20, RED, CLEAR_COLOR, -1), new Cleared(20, 6), new AnnouncedOne(20)),
                action(new Drew(10, 2))));
        roundTrip(update);
        // 独立核对整个动作区，避免编解码两端同时夹带实例 ID 或被清空的暗牌。
        byte[] actual = new byte[buf.writerIndex() - start];
        buf.getBytes(start, actual);
        assertArrayEquals(new byte[]{2, 0, 3, 0, 0, 0, 4, -1, 3, 0, 6, 4, 0, 0, 1, 1, 1, 2}, actual);
    }

    @Test
    public void settlementMustBeLastAndRemovalCannotCarryEvents() {
        var win = action(new RoundEnded(OptionalInt.of(20)));
        roundTrip(packet(true, List.of(win)));
        roundTrip(packet(true, List.of(action(new RoundEnded(OptionalInt.empty())))));
        assertThrows(IllegalArgumentException.class, () -> packet(false, List.of(win)));
        assertThrows(IllegalArgumentException.class, () -> packet(true, List.of(win, action(new Drew(10, 1)))));
        assertThrows(IllegalArgumentException.class, () -> new TabletopUpdate(1, KEY, Optional.empty(), List.of(win)));
    }

    @Test
    public void limitsApplyAcrossTheWholePacket() {
        var group = new PublicAction(Collections.nCopies(16, new Drew(20, 1)));
        roundTrip(packet(false, Collections.nCopies(32, group)));
        assertThrows(IllegalArgumentException.class, () -> packet(false, Collections.nCopies(33, group)));
        assertThrows(IllegalArgumentException.class, () -> packet(false, List.of(action())));
        var full = new PublicAction(Collections.nCopies(512, new Drew(20, 1)));
        assertThrows(IllegalArgumentException.class, () -> packet(false, List.of(full, group)));
        int start = batchStart();
        roundTrip(packet(false, List.of(full)));
        buf.readerIndex(0);
        buf.setByte(start, 2);
        buf.writeShort(1).writeByte(4).writeByte(0);
        assertThrows(IllegalArgumentException.class, () -> TabletopUpdate.decode(buf));
    }

    @Test
    public void recycleLeavesOneTopCardInEitherDeck() {
        for (int size : List.of(122, 124)) {
            roundTrip(packet(false, List.of(action(new Recycled(size - 1)))));
        }
    }

    @Test
    public void refusesMalformedBatches() {
        reject(33);
        reject(1, 0, 0);
        reject(1, 2, 1);
        reject(1, 0, 1, 255);
        reject(1, 0, 1, 4, 2);
        reject(1, 0, 1, 5, 0, 255);
        reject(1, 0, 1, 6, 0, 1, 2, 0);
        reject(1, 0, 1, 1, 0, 13);
        reject(1, 0, 1, 2, 124);
        reject(1, 0, 1, 3, 0, 22);
        reject(1, 0, 1, 1, 0);
        reject(0, 1);
    }

    @Test
    public void rejectsUnknownSeatAndOversizedCountsBeforeByteTruncation() {
        for (Event event : List.of(new Drew(99, 1), new Drew(20, 257), new Recycled(124), new Cleared(10, 22))) {
            buf.clear();
            assertThrows(IllegalArgumentException.class, () -> packet(false, List.of(action(event))).encode(buf));
        }
    }

    private void reject(int... suffix) {
        int start = batchStart();
        buf.writerIndex(start);
        for (int value : suffix) buf.writeByte(value);
        assertThrows(IllegalArgumentException.class, () -> TabletopUpdate.decode(buf));
    }

    private int batchStart() {
        buf.clear();
        packet(false, List.of()).encode(buf);
        return buf.writerIndex() - 1;
    }

    private void roundTrip(TabletopUpdate update) {
        buf.clear();
        update.encode(buf);
        assertEquals(update, TabletopUpdate.decode(buf));
        assertFalse(buf.isReadable());
    }

    private static PublicAction action(Event... events) {
        return new PublicAction(List.of(events));
    }

    private static TabletopUpdate packet(boolean settled, List<PublicAction> actions) {
        var view = new ColorCardsTabletop(KEY.tableId(), KEY.roundId(), settled ? Phase.SETTLED : Phase.PLAYING,
                new PublicPiles(107, 1, NUMBER, 7, RED, false),
                List.of(new Hand(20, 1, Optional.empty(), settled ? 0 : 7), new Hand(10, 3, Optional.empty(), 7)),
                settled ? Optional.empty() : Optional.of(new PublicTurn(20, false, true, 0, Optional.empty())));
        return new TabletopUpdate(1, KEY, Optional.of(view), actions);
    }
}
