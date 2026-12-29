package dev.gameplat.common.world.room;

import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import java.util.Map;
import java.util.List;
import java.util.UUID;

import static dev.gameplat.common.network.RoomView.Action.*;
import static org.junit.Assert.*;

public class DoudizhuRoomTest {
    private final UUID table = UUID.randomUUID();
    private final UUID host = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();

    @Test
    public void maidsCountAsReadyOnlyAfterMatchingActualSeatAndIdentity() {
        for (var game : List.of(ColorCards.GAME, Doudizhu.GAME, TexasHoldem.GAME)) {
            var room = new GameRoom(game, TableSeats.capacity(game));
            var maid = new RoomViews.Occupant(b, "小明", true);
            var other = new RoomViews.Occupant(c, "小明", true);
            var player = new RoomViews.Occupant(host, "Host", false);
            assertTrue(RoomViews.confirmedMembers(room, Map.of(1, maid)).isEmpty());
            room.joinMaid(b, 1, 15);
            assertTrue(RoomViews.confirmedMembers(room, Map.of()).isEmpty());
            assertTrue(RoomViews.confirmedMembers(room, Map.of(0, maid)).isEmpty());
            assertTrue(RoomViews.confirmedMembers(room, Map.of(1, other)).isEmpty());
            assertTrue(RoomViews.confirmedMembers(room, Map.of(1, new RoomViews.Occupant(b, "B", false))).isEmpty());
            assertEquals(NONE, RoomViews.hostAction(game, room, b, 15));
            room.join(host, 0);
            assertEquals(game.equals(Doudizhu.GAME) ? FILL_ONLY : START, RoomViews.hostAction(game, room, host, 15));
            room.joinMaid(c, 3, 15);
            var members = RoomViews.confirmedMembers(room, Map.of(0, player, 1, maid, 3, other)).orElseThrow();
            assertTrue(members.get(0).maid());
            assertTrue(members.get(0).ready());
            assertFalse(members.get(0).host());
            assertTrue(members.get(1).host());
            assertFalse(members.get(1).maid());
            assertEquals(c, members.get(2).playerId());
            assertEquals(START, RoomViews.hostAction(game, room, host, 15));
            assertTrue(room.requestStart(host, room.startRevision(), members.size()));
        }
    }

    @Test
    public void holdemReservesOneOfEightChairsUntilFirstHumanArrives() {
        var room = new GameRoom(TexasHoldem.GAME, 8);
        for (int i = 0; i < 7; i++) {
            assertEquals(GameRoom.JoinResult.JOINED, room.joinMaid(new UUID(0, i + 1), i, 255));
        }
        assertFalse(room.canJoinMaid(7, 255));
        assertTrue(room.host().isEmpty());
        assertEquals(NONE, RoomViews.hostAction(TexasHoldem.GAME, room, host, 255));
        assertEquals(GameRoom.JoinResult.JOINED, room.join(host, 7));
        assertEquals(START, RoomViews.hostAction(TexasHoldem.GAME, room, host, 255));
    }

    @Test
    public void boundPlayerRestoresOrReturnsAndNeverRequestsGuestManagement() {
        for (boolean sneaking : new boolean[] {false, true}) {
            assertEquals(RoomViews.Click.RESTORE, RoomViews.click(true, true, sneaking, true, true));
            assertEquals(RoomViews.Click.RETURN, RoomViews.click(true, false, sneaking, true, true));
        }
    }

    @Test
    public void onlyExplicitOnFootInteractionRequestsAccessForAnOutsider() {
        assertEquals(RoomViews.Click.IGNORE, RoomViews.click(false, false, false, true, true));
        assertEquals(RoomViews.Click.IGNORE, RoomViews.click(false, true, false, true, true));
        assertEquals(RoomViews.Click.IGNORE, RoomViews.click(false, true, true, true, true));
        assertEquals(RoomViews.Click.IGNORE, RoomViews.click(false, false, true, false, true));
        assertEquals(RoomViews.Click.IGNORE, RoomViews.click(false, false, true, true, false));
        assertEquals(RoomViews.Click.REQUEST_ACCESS, RoomViews.click(false, false, true, true, true));
    }

    private GameRoom readyRoom(GameDefinition game) {
        var room = new GameRoom(game, game.equals(TexasHoldem.GAME) ? 8 : 4);
        room.join(host, 3);
        room.join(b, 0);
        room.join(c, 1);
        room.setReady(b, true);
        room.setReady(c, true);
        assertEquals(GameRoom.StartCheck.ALLOWED, room.checkStart(host));
        return room;
    }

    @Test
    public void bothGamesOfferStartAndReadOnlyRoomInspection() {
        assertTrue(GamePanels.forGame(ColorCards.GAME.id()).returnFromOtherChair());
        assertFalse(GamePanels.forGame(Doudizhu.GAME.id()).returnFromOtherChair());
        assertThrows(IllegalArgumentException.class, () -> GamePanels.forGame(new GameId("unknown")));
        var poker = readyRoom(Doudizhu.GAME);
        assertEquals(START, RoomViews.hostAction(Doudizhu.GAME, poker, host, 0b1111));
        assertEquals(NONE, RoomViews.hostAction(Doudizhu.GAME, poker, b, 0b1111));
        assertFalse(poker.startAccepted());
        var target = new WatchTarget(UUID.randomUUID());
        assertTrue(target.canWatch(Doudizhu.GAME));

        var colors = readyRoom(ColorCards.GAME);
        assertTrue(target.canWatch(ColorCards.GAME));
        assertEquals(START, RoomViews.hostAction(ColorCards.GAME, colors, host, 0b1111));
        assertTrue(colors.requestStart(host, colors.startRevision()));
        assertEquals(START_ACCEPTED, RoomViews.hostAction(ColorCards.GAME, colors, host, 0b1111));
    }

    @Test
    public void unknownOrConflictingDefinitionsCannotWatchOrStart() {
        for (var game : List.of(new GameDefinition(new GameId("unknown"), 3, 3),
                new GameDefinition(Doudizhu.GAME.id(), 2, 4))) {
            assertFalse(new WatchTarget(table).canWatch(game));
            assertEquals(NONE, RoomViews.hostAction(game, readyRoom(game), host, 15));
        }
    }

    @Test
    public void hostCannotStartWithPhantomChairsOrWhenAnOccupiedChairIsMissing() {
        for (var game : List.of(ColorCards.GAME, Doudizhu.GAME, TexasHoldem.GAME)) {
            var room = readyRoom(game);
            int high = 1 << TableSeats.capacity(game);
            assertEquals(NONE, RoomViews.hostAction(game, room, host, high | 15));
            assertEquals(NONE, RoomViews.hostAction(game, room, host, 0b0111));
            assertEquals(START, RoomViews.hostAction(game, room, host, 0b1011));
        }
    }

    @Test
    public void soloHostNeedsEnoughRealChairsToFill() {
        for (var game : List.of(ColorCards.GAME, Doudizhu.GAME, TexasHoldem.GAME)) {
            var room = new GameRoom(game, TableSeats.capacity(game));
            room.join(host, 3);
            for (int mask = 0b1000; mask <= 0b1111; mask++) {
                var expected = Integer.bitCount(mask) < game.minPlayers() ? NEED_CHAIRS : FILL_ONLY;
                assertEquals(expected, RoomViews.hostAction(game, room, host, mask));
                assertEquals(NONE, RoomViews.hostAction(game, room, b, mask));
            }
            assertTrue(room.requestStart(host, room.startRevision(), game.minPlayers()));
            assertEquals(START_ACCEPTED, RoomViews.hostAction(game, room, host, 0b1111));
        }
    }

    @Test
    public void bothStartModesWaitForEveryGuest() {
        for (var game : List.of(ColorCards.GAME, Doudizhu.GAME, TexasHoldem.GAME)) {
            var room = new GameRoom(game, TableSeats.capacity(game));
            room.join(host, 3);
            room.join(b, 1);
            assertEquals(NONE, RoomViews.hostAction(game, room, host, 0b1111));
            room.setReady(b, true);
            var expected = game.equals(Doudizhu.GAME) ? FILL_ONLY : START;
            assertEquals(expected, RoomViews.hostAction(game, room, host, 0b1111));
            room.setReady(b, false);
            assertEquals(NONE, RoomViews.hostAction(game, room, host, 0b1111));
        }
    }

    @Test
    public void doudizhuCannotStartOrRestoreColorCardsEvenWithAValidThreePlayerSave() {
        var poker = new TableMatchStorage(Doudizhu.GAME.id());
        var names = Map.of(host, "Host", b, "B", c, "C");
        var started = poker.start(table, readyRoom(Doudizhu.GAME).members(), names, 42L, () -> {}, () -> {});
        assertTrue(started instanceof DoudizhuSession);
        assertTrue(poker.activeSession(ColorCardsSession.class).isEmpty());
        poker.clear();
        var colors = new TableMatchStorage(ColorCards.GAME.id());
        colors.start(table, readyRoom(ColorCards.GAME).members(), names, 42L, () -> {}, () -> {});
        var tag = new CompoundTag();
        colors.save(tag);
        colors.load(table, tag, () -> {}, () -> {});
        assertTrue(colors.hasActiveMatch());

        poker.load(table, tag, () -> {}, () -> {});
        assertFalse(poker.hasActiveMatch());
        assertTrue(poker.latestSession(ColorCardsSession.class).isEmpty());
        assertTrue(poker.latestSession(ColorCardsSession.class).map(ColorCardsSession::tabletop).isEmpty());
        assertTrue(poker.hasBlockedCorruptSnapshot());
        var preserved = new CompoundTag();
        poker.save(preserved);
        assertEquals(tag, preserved);
    }
}
