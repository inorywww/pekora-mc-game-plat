package dev.gameplat.common.world.room;

import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import java.util.Map;
import java.util.UUID;

import static dev.gameplat.common.network.RoomView.Action.*;
import static org.junit.Assert.*;

public class DoudizhuRoomTest {
    private final UUID table = UUID.randomUUID();
    private final UUID host = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();

    @Test
    public void boundPlayerRestoresOrReturnsAndNeverRequestsGuestManagement() {
        for (boolean sneaking : new boolean[] {false, true}) {
            assertEquals(PokerPanels.Click.RESTORE, PokerPanels.click(true, true, sneaking));
            assertEquals(PokerPanels.Click.RETURN, PokerPanels.click(true, false, sneaking));
        }
    }

    @Test
    public void onlyExplicitOnFootInteractionRequestsAccessForAnOutsider() {
        assertEquals(PokerPanels.Click.IGNORE, PokerPanels.click(false, false, false));
        assertEquals(PokerPanels.Click.IGNORE, PokerPanels.click(false, true, false));
        assertEquals(PokerPanels.Click.IGNORE, PokerPanels.click(false, true, true));
        assertEquals(PokerPanels.Click.REQUEST_ACCESS, PokerPanels.click(false, false, true));
    }

    private GameRoom readyRoom(GameDefinition game) {
        var room = new GameRoom(game, TableSeats.CAPACITY);
        room.join(host, 3);
        room.join(b, 0);
        room.join(c, 1);
        room.setReady(b, true);
        room.setReady(c, true);
        assertEquals(GameRoom.StartCheck.ALLOWED, room.checkStart(host));
        return room;
    }

    @Test
    public void bothGamesOfferStartButOnlyColorCardsOffersSpectating() {
        var poker = readyRoom(Doudizhu.GAME);
        assertEquals(START, RoomViews.hostAction(Doudizhu.GAME, poker, host));
        assertEquals(NONE, RoomViews.hostAction(Doudizhu.GAME, poker, b));
        assertFalse(poker.startAccepted());
        assertFalse(WatchTarget.supportsSpectators(Doudizhu.GAME));

        var colors = readyRoom(ColorCards.GAME);
        assertTrue(WatchTarget.supportsSpectators(ColorCards.GAME));
        assertEquals(START, RoomViews.hostAction(ColorCards.GAME, colors, host));
        assertTrue(colors.requestStart(host, colors.startRevision()));
        assertEquals(START_ACCEPTED, RoomViews.hostAction(ColorCards.GAME, colors, host));
    }

    @Test
    public void doudizhuCannotStartOrRestoreColorCardsEvenWithAValidThreePlayerSave() {
        var poker = new TableMatchStorage(Doudizhu.GAME.id());
        var names = Map.of(host, "Host", b, "B", c, "C");
        assertThrows(IllegalStateException.class, () -> poker.startNew(table, readyRoom(Doudizhu.GAME).members(),
                names, 42L, () -> {}, () -> {}));
        var colors = new TableMatchStorage(ColorCards.GAME.id());
        colors.startNew(table, readyRoom(ColorCards.GAME).members(), names, 42L, () -> {}, () -> {});
        var tag = new CompoundTag();
        colors.save(tag);
        colors.load(table, tag, () -> {}, () -> {});
        assertTrue(colors.hasActiveMatch());

        poker.load(table, tag, () -> {}, () -> {});
        assertFalse(poker.hasActiveMatch());
        assertTrue(poker.latestSession().isEmpty());
        assertTrue(poker.tabletop().isEmpty());
        assertTrue(poker.hasBlockedCorruptSnapshot());
        var preserved = new CompoundTag();
        poker.save(preserved);
        assertEquals(tag, preserved);
    }
}
