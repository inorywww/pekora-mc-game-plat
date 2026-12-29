package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ui.UiMotion;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static dev.gameplat.common.client.room.RoomPanelFrame.Target.*;
import static org.junit.Assert.*;

public class RoomPanelFrameTest {
    private static RoomView view(GameDefinition game, int mask, int count, long revision) {
        var members = IntStream.range(0, count).mapToObj(i -> new RoomView.Member(
                new UUID(0, i), "Player" + i, i, i == 0, i != 0)).toList();
        return new RoomView(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, new UUID(1, 2),
                game.id(), game.maxPlayers(), mask, members,
                game.supportsPlayerCount(count) ? RoomView.Action.START : RoomView.Action.FILL_ONLY, revision);
    }

    @Test
    public void clickAtVisibleStartEdgeOnSlideInNeverFillsFiveEmptyChairs() {
        var room = view(ColorCards.GAME, 255, 3, 7);
        assertTrue(RoomPanelFrame.create(480, 280, room, 0).isEmpty());
        var moving = RoomPanelFrame.create(480, 280, room, UiMotion.progress(0, 52)).orElseThrow();
        // 同一坐标在静止布局上已经是右按钮，滑入时仍位于左按钮。
        assertTrue(moving.box().onFill(400, 212));
        assertEquals(ACTION, moving.target(room, 400, 212));
        var still = RoomPanelFrame.create(480, 280, room, 1).orElseThrow();
        assertEquals(FILL, still.target(room, 400, 212));
        var pressed = moving.press(room, 0, 480, 280, 400, 212).orElseThrow();
        assertNotEquals(pressed, still.press(room, 0, 480, 280, 400, 212).orElseThrow());
        assertEquals(pressed, still.press(room, 0, 480, 280, 367, 212).orElseThrow());
    }

    @Test
    public void guideNavigationAndStartAreBoundToTheirPresentedPageAndRoomVersion() {
        var room = view(TexasHoldem.GAME, 255, 2, 9);
        var newer = view(TexasHoldem.GAME, 255, 2, 10);
        var frame = RoomPanelFrame.create(640, 360, room, 1).orElseThrow();
        var layout = frame.guide(640, 360);
        double next = layout.left() + 333 * layout.scale(), y = layout.top() + 277 * layout.scale();
        var press = frame.press(room, 1, 640, 360, next, y).orElseThrow();
        assertEquals(press, frame.press(room, 1, 640, 360, next + 3, y + 2).orElseThrow());
        assertNotEquals(press, frame.press(room, 2, 640, 360, next, y).orElseThrow());
        assertNotEquals(press, frame.press(room, 1, 640, 360, layout.left() + 42 * layout.scale(), y).orElseThrow());
        assertTrue(frame.press(room, 1, 640, 360, layout.left() + 4, y).isEmpty());
        assertTrue(frame.press(newer, 1, 640, 360, next, y).isEmpty());
        int x = frame.box().left() + 12, start = frame.box().buttonTop() + 5;
        var down = frame.press(room, 1, 640, 360, x, start).orElseThrow();
        assertEquals(ACTION, down.target());
        var changed = RoomPanelFrame.create(640, 360, newer, 1).orElseThrow();
        assertNotEquals(down, changed.press(newer, 1, 640, 360, x, start).orElseThrow());
    }

    @Test
    public void departureBetweenDrawAndClickCannotTurnOneStartButtonIntoFill() {
        for (var game : List.of(ColorCards.GAME, Doudizhu.GAME)) {
            int full = Math.min(4, game.maxPlayers());
            var before = view(game, 15, full, 10);
            var after = view(game, 15, full - 1, 11);
            var old = RoomPanelFrame.create(480, 280, before, 1).orElseThrow();
            var next = RoomPanelFrame.create(480, 280, after, 1).orElseThrow();
            assertEquals(ACTION, old.target(before, 417, 212));
            assertEquals(NONE, old.target(after, 417, 212));
            assertEquals(FILL, next.target(after, 417, 212));
            assertEquals(NONE, next.target(view(game, 15, full - 1, 12), 417, 212));
        }
    }

    @Test
    public void slideIsInGuiCoordinatesEvenOnScaledPanelsAndDisabledStartStaysDisabled() {
        for (var game : List.of(ColorCards.GAME, Doudizhu.GAME)) {
            var room = view(game, 15, 1, 2);
            for (int[] size : new int[][]{{320, 240}, {1920, 1080}, {3840, 2160}}) {
                var moving = RoomPanelFrame.create(size[0], size[1], room, .5f).orElseThrow();
                var box = moving.box();
                int scale = box.scale();
                int left = box.left() * scale + 6;
                int fill = box.fillLeft() * scale + 6;
                int y = box.buttonTop() * scale;
                assertEquals(NONE, moving.target(room, left + 20 * scale, y));
                assertEquals(NONE, moving.target(room, fill - .01, y));
                assertEquals(FILL, moving.target(room, fill, y));
                assertEquals(LEADERBOARD, moving.target(room, left, (box.top() - 10) * scale));
                assertEquals(NONE, moving.target(room, left - .01, (box.top() - 10) * scale));
            }
        }
    }

    @Test
    public void onlyHoldemShowsHelpAndNeitherPageStealsReadyOrStart() {
        for (var game : List.of(ColorCards.GAME, Doudizhu.GAME, TexasHoldem.GAME)) {
            var room = view(game, 7, 2, 1);
            var frame = RoomPanelFrame.create(640, 360, room, 1).orElseThrow();
            int y = frame.box().top() + 30;
            assertEquals(game == TexasHoldem.GAME ? INTRO : NONE, frame.target(room, 510, y));
            assertEquals(game == TexasHoldem.GAME ? RANKS : NONE, frame.target(room, 590, y));
            assertEquals(NONE, frame.target(view(game, 7, 2, 2), 590, y));
        }
        for (int n = 1; n <= 8; n++) {
            var room = view(TexasHoldem.GAME, 255, n, 9);
            for (var size : List.of(new int[]{320, 240}, new int[]{480, 270}, new int[]{640, 360}, new int[]{1920, 1080})) {
                var frame = RoomPanelFrame.create(size[0], size[1], room, .5f).orElseThrow();
                var box = frame.box();
                var layout = frame.guide(size[0], size[1]);
                int scale = box.scale();
                assertEquals(INTRO, frame.target(room, 6 + (box.left() + 10) * scale, (box.top() + 19) * scale));
                assertTrue(layout.scale() > 0 && layout.top() >= 0 && layout.left() >= 0);
                assertTrue(layout.left() + layout.scale() * 428 <= box.left()
                        || layout.top() + layout.scale() * 300 < box.buttonTop());
                assertTrue(box.bottom() * scale <= size[1] - 42);
            }
        }
    }
}
