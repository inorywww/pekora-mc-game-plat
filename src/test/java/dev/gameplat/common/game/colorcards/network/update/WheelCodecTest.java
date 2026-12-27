package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStarted;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStopped;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Recycled;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage.*;
import static org.junit.Assert.*;

public class WheelCodecTest {
    private static final TabletopUpdate.Key KEY = new TabletopUpdate.Key(
            ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, new UUID(1, 0), new UUID(1, 1));
    private static final List<Integer> SEATS = List.of(42, 60, 13);
    private static final PublicWheel START = new PublicWheel(4, 42, 13, SPIN, 1, -1, 0, NONE);
    private static final PublicWheel STOP = new PublicWheel(4, 42, 13, DEAL, 2, 0, 0, NONE);
    private final FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

    @After public void release() {
        buf.release();
    }

    @Test
    public void wireOmitsUnrevealedFieldsAndPreservesOldCardIds() {
        assertEquals(7, SHIELD.ordinal());
        assertEquals(8, LIGHTNING.ordinal());
        assertEquals(9, WHEEL.ordinal());
        assertProgress(START, 1, 4, 0, 2, 0, 1, 0);
        assertProgress(new PublicWheel(4, 42, 13, BRAKE, 5, 7, 0, NONE), 1, 4, 0, 2, 1, 5, 0, 7);
        assertProgress(STOP, 1, 4, 0, 2, 2, 2, 0, 0);
        assertProgress(STOP.withElapsed(1500), 1, 4, 0, 2, 2, 0xdc, 11, 0, 0);
        assertProgress(new PublicWheel(4, 42, 13, PASS, 5, 0, 8, NONE), 1, 4, 0, 2, 3, 5, 8, 0);
        assertProgress(new PublicWheel(4, 42, 13, SODA, 6, 0, 8, GREEN), 1, 4, 0, 2, 4, 6, 8, 0, 3);
        assertEvent(START, new WheelStarted(42, 13), 17, 0, 2);
        assertEvent(STOP, new WheelStopped(13, 0), 18, 2, 0);
    }

    private void assertProgress(PublicWheel wheel, int... expected) {
        buf.clear();
        WheelCodec.write(buf, Optional.of(wheel), SEATS);
        assertEquals(expected.length, buf.readableBytes());
        for (int b : expected) assertEquals(b, buf.readUnsignedByte());
        buf.readerIndex(0);
        assertEquals(wheel, WheelCodec.read(buf, SEATS).orElseThrow());
    }

    private void assertEvent(PublicWheel wheel, PublicAction.Event event, int... expected) {
        var packet = packet(wheel, wheel.durationMillis(), event);
        buf.clear();
        packet.encode(buf);
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], buf.getUnsignedByte(buf.writerIndex() - expected.length + i));
        }
        assertEquals(packet, TabletopUpdate.decode(buf));
    }

    @Test
    public void invalidSeatStageElapsedAndRollCannotBecomeAValidProgress() {
        rejectProgress(2);
        rejectProgress(1, 0, 0, 2, 0, 1, 0);
        rejectProgress(1, 4, 3, 2, 0, 1, 0);
        rejectProgress(1, 4, 0, 3, 0, 1, 0);
        rejectProgress(1, 4, 0, 0, 0, 1, 0);
        rejectProgress(1, 4, 0, 2, 1, 0xe9, 7, 0, 0); // 减速超时
        rejectProgress(1, 4, 0, 2, 5, 1, 0);
        rejectProgress(1, 4, 0, 2, 2, 0xdd, 11, 0, 0); // 停针后 1501 毫秒
        rejectProgress(1, 4, 0, 2, 3, 0xe9, 7, 8, 0); // 传瓶仍只有 1000 毫秒
        rejectProgress(1, 4, 0, 2, 2, 2, 8, 8);
        rejectProgress(1, 4, 0, 2, 3, 5, 0, 0);
        rejectProgress(1, 4, 0, 2, 4, 6, 9, 0, 0);
        rejectProgress(1, 4, 0, 2, 4, 6, 8, 0, 4);
        rejectProgress(1, 4, 0, 2, 4, 6, 8, 0, 255);
    }

    private void rejectProgress(int... bytes) {
        buf.clear();
        for (int b : bytes) buf.writeByte(b);
        assertThrows(IllegalArgumentException.class, () -> WheelCodec.read(buf, SEATS));
    }

    @Test
    public void directionDurationAndEventsMustAgreeWithSnapshot() {
        var wrongWay = new PublicWheel(4, 42, 60, SPIN, 0, -1, 0, NONE);
        assertThrows(IllegalArgumentException.class, () -> packet(wrongWay, 2000));
        assertThrows(IllegalArgumentException.class, () -> packet(START, 1000));
        assertThrows(IllegalArgumentException.class, () -> packet(START, 2000, new WheelStarted(42, 60)));
        assertThrows(IllegalArgumentException.class, () -> packet(START, 2000, new WheelStopped(13, 0)));
        assertThrows(IllegalArgumentException.class, () -> packet(STOP, 1000));
        assertThrows(IllegalArgumentException.class, () -> packet(STOP, 1500, new WheelStopped(60, 0)));
        assertThrows(IllegalArgumentException.class, () -> packet(STOP, 1500, new WheelStopped(13, 2)));
        var zero = new PublicWheel(4, 42, 13, DEAL, 0, 2, 0, NONE);
        assertThrows(IllegalArgumentException.class, () -> packet(zero, 1500, new WheelStopped(13, 2), new Drew(13, 1)));
        assertThrows(IllegalArgumentException.class, () -> packet(STOP, 1500, new WheelStopped(13, 0),
                new Drew(13, 3), new Recycled(22), new Drew(13, 6)));
        var split = packet(STOP, 1500, new WheelStopped(13, 0), new Drew(13, 3), new Recycled(22), new Drew(13, 5));
        split.encode(buf);
        assertEquals(split, TabletopUpdate.decode(buf));
    }

    @Test
    public void onePacketCannotRestartTheWheelOrRefillItsDrawAllowance() {
        var start = action(new WheelStarted(42, 13));
        var stop = action(new WheelStopped(13, 0));
        var draw = action(new Drew(13, 1));
        var zero = new PublicWheel(4, 42, 13, DEAL, 0, 2, 0, NONE);
        assertThrows(IllegalArgumentException.class, () -> batch(START, start, draw));
        assertThrows(IllegalArgumentException.class, () -> batch(START, start, start));
        assertThrows(IllegalArgumentException.class, () -> batch(zero, action(new WheelStopped(13, 2)), draw));
        assertThrows(IllegalArgumentException.class, () -> batch(STOP, stop, draw, stop));
        assertThrows(IllegalArgumentException.class, () -> batch(STOP, stop, start));
        assertThrows(IllegalArgumentException.class, () -> batch(STOP, start, draw, stop));
        assertThrows(IllegalArgumentException.class, () -> batch(STOP, stop, action(new Drew(13, 8)), draw));
        assertThrows(IllegalArgumentException.class, () -> batch(STOP, stop, action(new Drew(60, 1))));
        // 前家的摸牌在转盘开始之前，同刻发包也不应计入转盘。第一批跨洗牌时累计八张。
        var allowed = batch(STOP, action(new Drew(60, 1)), start, stop, action(new Drew(13, 3)),
                action(new Recycled(22), new Drew(13, 5)));
        allowed.encode(buf);
        assertEquals(allowed, TabletopUpdate.decode(buf));
        buf.setByte(buf.writerIndex() - 1, 6);
        buf.readerIndex(0);
        assertThrows(IllegalArgumentException.class, () -> TabletopUpdate.decode(buf));
    }

    @Test
    public void sodaMayArriveSeparatelyOrInTheSamePacketButOnlyOneBurstCanAddCards() {
        var soda = new PublicWheel(4, 42, 13, SODA, 0, 0, 8, RED);
        var stop = action(new WheelStopped(13, 0), new Drew(13, 8));
        var pass = action(new LightningEffect.Passed(42, 13, false, 8));
        var check = action(new LightningEffect.Checked(13, RED, RED, 8));
        var burst = action(new LightningEffect.Accepted(13, 8));
        var draw = action(new Drew(13, 3), new Recycled(22), new Drew(13, 5));
        var extra = action(new Drew(13, 1));
        for (var packet : List.of(batch(soda, check, burst, draw), batch(soda, stop, pass, check, burst, draw))) {
            buf.clear();
            packet.encode(buf);
            assertEquals(packet, TabletopUpdate.decode(buf));
        }
        assertThrows(IllegalArgumentException.class, () -> batch(soda, stop, pass, draw));
        assertThrows(IllegalArgumentException.class, () -> batch(soda, check, draw));
        assertThrows(IllegalArgumentException.class, () -> batch(soda, stop, pass, check, burst, draw, extra));
        assertThrows(IllegalArgumentException.class, () -> batch(soda, check, burst, draw, burst));
        assertThrows(IllegalArgumentException.class, () -> batch(soda, check, burst, action(new Drew(42, 1))));
        assertThrows(IllegalArgumentException.class, () -> batch(soda, check, check));
        assertThrows(IllegalArgumentException.class, () -> batch(soda, pass, pass));
        assertThrows(IllegalArgumentException.class, () -> batch(STOP, stop, burst));
    }

    private static PublicAction action(PublicAction.Event... events) {
        return new PublicAction(List.of(events));
    }

    private TabletopUpdate batch(PublicWheel wheel, PublicAction... actions) {
        var snapshot = packet(wheel, wheel.durationMillis()).tabletop();
        return new TabletopUpdate(1, KEY, snapshot, List.of(actions));
    }

    @Test
    public void corruptEventFieldsAndTruncationAreRejectedOnReceive() {
        for (var packet : List.of(packet(START, 2000, new WheelStarted(42, 13)),
                packet(STOP, 1500, new WheelStopped(13, 0)))) {
            for (int offset : List.of(1, 2)) {
                buf.clear();
                packet.encode(buf);
                buf.setByte(buf.writerIndex() - offset, 8);
                assertThrows(IllegalArgumentException.class, () -> TabletopUpdate.decode(buf));
            }
            buf.clear();
            packet.encode(buf);
            buf.writerIndex(buf.writerIndex() - 1);
            assertThrows(IllegalArgumentException.class, () -> TabletopUpdate.decode(buf));
        }
    }

    private TabletopUpdate packet(PublicWheel wheel, int transition, PublicAction.Event... events) {
        var turn = new PublicTurn(wheel.actingSeat(), false, false, 0, Optional.empty(), transition, Optional.of(wheel));
        var view = new ColorCardsTabletop(KEY.tableId(), KEY.roundId(), ColorCardsTabletop.Phase.PLAYING,
                new PublicPiles(101, 2, WHEEL, -1, NONE, false),
                List.of(new Hand(42, 0, Optional.empty(), 7), new Hand(60, 1, Optional.empty(), 7),
                        new Hand(13, 3, Optional.empty(), 7)), Optional.of(turn));
        return new TabletopUpdate(1, KEY, Optional.of(view),
                events.length == 0 ? List.of() : List.of(new PublicAction(List.of(events))));
    }
}
