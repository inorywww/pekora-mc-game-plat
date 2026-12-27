package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.game.colorcards.persistence.ColorCardsNbt;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltySent;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStarted;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel.*;
import static org.junit.Assert.*;

public class EightSeatSyncTest {
    private static final UUID TABLE = new UUID(80, 0);
    private static final ResourceLocation DIM = ResourceLocation.tryParse("minecraft:overworld");
    private static final List<Member> MEMBERS = IntStream.range(0, 8)
            .mapToObj(i -> new Member(new UUID(81, i), i, 80 + i)).toList();
    private static final List<Integer> ORDER = List.of(80, 84, 81, 85, 82, 86, 83, 87);
    private static final String WHEEL = "none/wheel/1";
    private final FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
    private long now;

    @After
    public void release() {
        buf.release();
    }

    @Test
    public void openingAndCornerWheelUseSameSeatsAcrossPrivatePublicAndSavedState() throws Exception {
        // 7 号角位先手，转盘跨过一圈的接缝，目标是 0 号正位。
        var ids = new ArrayList<>(StandardDeck.WHEEL.contents().stream().map(Card::id).toList());
        Collections.swap(ids, 0, ids.indexOf(WHEEL));
        Collections.swap(ids, 56, ids.indexOf("red/9/1"));
        var random = RoundRandom.scripted(3, ORDER, ids, 87, List.of());
        var game = SessionFixture.start(TABLE, MEMBERS, Map.of(), random, () -> now, () -> {});
        var open = publicPacket(game, 1);
        assertTrue(open.opening());
        var board = open.tabletop().orElseThrow();
        assertEquals(67, board.piles().stockSize());
        assertEquals(ORDER, board.hands().stream().map(Hand::seat).toList());
        assertEquals(List.of(0, 4, 1, 5, 2, 6, 3, 7), board.hands().stream().map(Hand::chairIndex).toList());
        var dealt = new HashSet<String>();
        for (var member : MEMBERS) {
            var view = privatePacket(game, member.playerId());
            assertEquals(ORDER, view.seats().stream().map(ColorCardsSnapshot.SeatEntry::seat).toList());
            var personal = view.personal().orElseThrow();
            assertEquals(member.seatId(), personal.seat());
            assertEquals(7, personal.hand().size());
            for (var card : personal.hand()) assertTrue(dealt.add(card.id()));
        }
        assertEquals(new HashSet<>(ids.subList(0, 56)), dealt);

        now += 5_000;
        assertTrue(game.tick());
        var actor = MEMBERS.get(7).playerId();
        var token = privatePacket(game, actor).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(actor, token, List.of(WHEEL)).accepted());
        var spin = publicPacket(game, 2);
        assertTrue(spin.actions().stream().flatMap(action -> action.events().stream())
                .anyMatch(new WheelStarted(87, 80)::equals));
        var wheel = spin.tabletop().orElseThrow().turn().orElseThrow().wheel().orElseThrow();
        assertEquals(wheel, privatePacket(game, actor).table().orElseThrow().wheel().orElseThrow());

        var tag = ColorCardsNbt.write(game);
        assertEquals(3, tag.getInt("FormatVersion"));
        var restored = restore(ColorCardsNbt.read(tag));
        for (var member : MEMBERS) assertTrue(restored.updatePresence(member.playerId(), Presence.SEATED));
        assertFalse(restored.paused());
        assertEquals(game.seatChairs(), restored.seatChairs());
        assertEquals(game.tabletop(), restored.tabletop());
        assertFalse(publicPacket(restored, 3).opening());
        now += wheel.durationMillis();
        assertTrue(restored.tick());
        assertEquals(7, privatePacket(restored, MEMBERS.get(0).playerId()).personal().orElseThrow().hand().size());
        now += 1000;
        assertTrue(restored.tick());
        assertEquals(15, privatePacket(restored, MEMBERS.get(0).playerId()).personal().orElseThrow().hand().size());

        // 按正式接口委托电脑打到结算，确认八行结果都能下发且不再含手牌。
        for (var member : MEMBERS) {
            assertTrue(restored.assignComputer(member.seatId(), SeatControl.computer(member.playerId()),
                    SeatControl.ComputerRole.REGULAR, member.seatId()));
        }
        for (int step = 0; restored.isActive() && step < 2_000; step++) {
            now += 3000;
            assertTrue(restored.serverTick());
            restored.drainFrame();
        }
        assertTrue(restored.isSettled());
        var end = privatePacket(restored, actor);
        assertTrue(end.personal().isEmpty());
        assertEquals(8, end.settlement().orElseThrow().entries().size());
    }

    @Test
    public void defensiveReverseReflectsAcrossCornerAndSkipContinuesOnTheNewSide() {
        var ids = new ArrayList<>(StandardDeck.WHEEL.contents().stream().map(Card::id).toList());
        Collections.swap(ids, 0, ids.indexOf("red/draw_two/1"));
        Collections.swap(ids, 1, ids.indexOf("red/reverse/1"));
        Collections.swap(ids, 8, ids.indexOf("red/skip/1"));
        Collections.swap(ids, 56, ids.indexOf("red/9/1"));
        var random = RoundRandom.scripted(8, ORDER, ids, 87, List.of());
        var game = SessionFixture.start(TABLE, MEMBERS, Map.of(), random, () -> now, () -> {});
        publicPacket(game, 1);
        now += 5_000;
        assertTrue(game.tick());
        penalty(game, 2, 7, 0, "red/draw_two/1", CardKind.DRAW_TWO, true);
        penalty(game, 3, 0, 7, "red/reverse/1", CardKind.REVERSE, false);
        penalty(game, 4, 7, 3, "red/skip/1", CardKind.SKIP, false);
    }

    private void penalty(ColorCardsSession game, int sequence, int from, int to, String card, CardKind kind,
                         boolean clockwise) {
        var actor = MEMBERS.get(from).playerId();
        var token = privatePacket(game, actor).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(actor, token, List.of(card)).accepted());
        var packet = publicPacket(game, sequence);
        var turn = packet.tabletop().orElseThrow().turn().orElseThrow();
        assertEquals(clockwise, turn.clockwise());
        assertEquals(80 + to, turn.seat());
        assertEquals(2, turn.penalty());
        assertTrue(packet.actions().stream().flatMap(action -> action.events().stream())
                .anyMatch(new PenaltySent(80 + from, 80 + to, kind, 2)::equals));
    }

    @Test
    public void companionRostersSurviveReloadAndLastMaidCanBecomeSeventhComputer() throws Exception {
        var bots = new HashMap<Integer, ComputerAppearance>();
        for (int i = 1; i <= 6; i++) bots.put(80 + i, ComputerAppearance.values()[i - 1]);
        var roster = new ComputerRoster(bots, Map.of(87, MEMBERS.get(7).playerId()));
        var game = ColorCardsSession.start(TABLE, MEMBERS, Map.of(), roster, 11, () -> {}, () -> {});
        var tag = ColorCardsNbt.write(game);
        assertEquals(5, tag.getInt("FormatVersion"));
        var restored = restore(ColorCardsNbt.read(tag));
        assertEquals(roster, restored.computers());
        assertTrue(restored.updatePresence(MEMBERS.get(0).playerId(), Presence.SEATED));
        assertTrue(restored.paused());
        assertTrue(restored.replaceMissingMaid(87));
        assertFalse(restored.paused());
        assertEquals(7, restored.computers().bySeat().size());
        var replaced = ColorCardsNbt.write(restored);
        assertEquals(4, replaced.getInt("FormatVersion"));
        assertEquals(restored.computers(), restore(ColorCardsNbt.read(replaced)).computers());
        tag.getList("Seats", Tag.TAG_COMPOUND).getCompound(7).putInt("Chair", 8);
        assertThrows(SnapshotException.class, () -> ColorCardsNbt.read(tag));
    }

    @Test
    public void managementSupportsEightRowsAndRejectsNinth() {
        var seats = IntStream.range(0, 8).mapToObj(i -> new OutsideManagement.Seat(ORDER.get(i), i + 1, "P" + i)).toList();
        var options = new OutsideManagement(DIM, BlockPos.ZERO, TABLE, new UUID(0, 8),
                1, new UUID(0, 9), false, seats);
        var update = new ColorCardsUpdate(Optional.empty(), CLOSE, Optional.of(options));
        update.encode(buf);
        assertEquals(update, ColorCardsUpdate.decode(buf));
        assertThrows(IllegalArgumentException.class, () -> new OutsideManagement.Seat(45, 9, "P9"));
    }

    private ColorCardsSession restore(ColorCardsNbt.Decoded data) throws SnapshotException {
        return ColorCardsSession.restore(TABLE, data.save(), data.seatChairs(), data.playerNames(),
                data.announceSeq(), data.announcedPlayer(), data.computers(), () -> now, () -> {}, () -> {});
    }

    private ColorCardsSnapshot privatePacket(ColorCardsSession session, UUID player) {
        var view = ColorCardsSync.project(DIM, BlockPos.ZERO, session, player);
        var update = new ColorCardsUpdate(Optional.of(view), OPEN);
        buf.clear();
        update.encode(buf);
        var decoded = ColorCardsUpdate.decode(buf);
        assertEquals(update, decoded);
        return decoded.snapshot().orElseThrow();
    }

    private TabletopUpdate publicPacket(ColorCardsSession session, int sequence) {
        var key = new TabletopUpdate.Key(DIM, BlockPos.ZERO, TABLE, session.roundId());
        var frame = session.drainFrame();
        var update = new TabletopUpdate(sequence, key, Optional.of(session.tabletop()), frame.actions(), frame.opening());
        buf.clear();
        update.encode(buf);
        var decoded = TabletopUpdate.decode(buf);
        assertEquals(update, decoded);
        return decoded;
    }
}
