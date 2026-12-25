package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.network.RoomView.Action.*;
import static org.junit.Assert.*;

public class RoomPanelTest {
    private static final RoomView.Member HOST = new RoomView.Member(new UUID(0, 1), "Host", 3, true, false);
    private static final RoomView.Member FIRST = new RoomView.Member(new UUID(0, 2), "First", 0, false, true);
    private static final RoomView.Member SECOND = new RoomView.Member(new UUID(0, 3), "Second", 1, false, true);

    private static RoomView room(GameDefinition game, int mask, RoomView.Action action, RoomView.Member... members) {
        return new RoomView(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, new UUID(1, 2),
                game.id(), game.maxPlayers(), mask, List.of(members), action, 42L);
    }

    @Test
    public void fullRoomKeepsHostInFourthRowAfterNetworkSync() {
        var sent = room(Doudizhu.GAME, 0b1111, NONE, HOST, FIRST, SECOND);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new RoomUpdate(Optional.of(sent), RoomUpdate.Panel.OPEN).encode(buffer);
            var view = RoomUpdate.decode(buffer).view().orElseThrow();
            assertEquals(sent, view);
            assertEquals(0, buffer.readableBytes());
            assertEquals("game.pekora_game_plat.doudizhu",
                    ((TranslatableContents) RoomPanel.title(view).getContents()).getKey());
            assertArrayEquals(new Object[]{3, 3}, ((TranslatableContents) RoomPanel.count(view).getContents()).getArgs());
            assertEquals(FIRST, RoomPanel.occupant(view, 0));
            assertEquals(SECOND, RoomPanel.occupant(view, 1));
            assertNull(RoomPanel.occupant(view, 2));
            assertEquals("swap_only", RoomPanel.emptySeatKey(view, 2));
            assertEquals(HOST, RoomPanel.occupant(view, 3));
            assertEquals(UiIcon.CROWN, RoomPanel.statusIcon(RoomPanel.occupant(view, 3)));
            assertEquals("unavailable", RoomPanel.actionKey(view, true));
            assertFalse(RoomPanel.actionable(view.action()));
            assertTrue(RoomPanel.hasLeaderboard(view));
            assertTrue(RoomPanel.isPoker(view));
        } finally {
            buffer.release();
        }
    }

    @Test
    public void openChairsMissingChairsAndColorCardsKeepTheirOwnLabels() {
        var waiting = room(Doudizhu.GAME, 0b1011, NONE, HOST, FIRST);
        assertEquals("wait_players", RoomPanel.actionKey(waiting, true));
        assertEquals("empty", RoomPanel.emptySeatKey(waiting, 1));
        assertEquals("missing", RoomPanel.emptySeatKey(waiting, 2));
        var guest = new RoomView.Member(SECOND.playerId(), SECOND.name(), 1, false, false);
        assertEquals("wait_players", RoomPanel.actionKey(room(Doudizhu.GAME, 0b1011, NONE, HOST, FIRST, guest), true));
        var colors = room(ColorCards.GAME, 0b1111, START, HOST, FIRST, SECOND);
        assertEquals("empty", RoomPanel.emptySeatKey(colors, 2));
        assertEquals("start", RoomPanel.actionKey(colors, true));
        assertTrue(RoomPanel.hasLeaderboard(colors));
        assertArrayEquals(new Object[]{3, 4}, ((TranslatableContents) RoomPanel.count(colors).getContents()).getArgs());
    }

    @Test
    public void buttonFollowsAllFourPhysicalRowsAtEveryScale() {
        for (int[] size : new int[][]{{320, 240}, {854, 480}, {1920, 1080}, {2560, 1440}}) {
            var box = RoomPanelLayout.fit(size[0], size[1]);
            assertEquals(4, box.rows());
            int x = (box.left() + box.width() / 2) * box.scale();
            int endOfRows = box.rowTop(3) + box.rowHeight();
            int y = (endOfRows + RoomPanelLayout.PADDING) * box.scale();
            assertFalse(box.onButton(x, y - 1));
            assertTrue(box.onButton(x, y));
            assertFalse(box.onButton(x, y + RoomPanelLayout.BUTTON_HEIGHT * box.scale()));
            assertTrue(box.bottom() * box.scale() <= size[1]);
        }
    }

    @Test
    public void hostSymbolTakesPrecedenceAndWaitingHasNoReadyCheck() {
        var player = new UUID(1, 2);
        for (boolean ready : new boolean[]{true, false}) {
            assertEquals(UiIcon.CROWN, RoomPanel.statusIcon(new RoomView.Member(player, "Host", 1, true, ready)));
            assertEquals(ready ? UiIcon.READY : UiIcon.WAITING,
                    RoomPanel.statusIcon(new RoomView.Member(player, "Guest", 2, false, ready)));
        }
    }

    @Test
    public void waitingSpectatingAndStartingNeverEnableTheButton() {
        assertFalse(RoomPanel.actionable(NONE));
        assertFalse(RoomPanel.actionable(START_ACCEPTED));
        assertTrue(RoomPanel.actionable(READY));
        assertTrue(RoomPanel.actionable(CANCEL_READY));
        assertTrue(RoomPanel.actionable(START));
    }
}
