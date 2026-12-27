package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ui.UiMotion;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.GameDefinition;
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
}
