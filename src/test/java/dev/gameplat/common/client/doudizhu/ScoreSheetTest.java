package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.Assert.*;

public class ScoreSheetTest {
    private static DoudizhuBoard board(int table, int round) {
        return new DoudizhuBoard(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(1, table), new UUID(2, round), "FINISH", false, 0, 1, -1, 1, 0,
                List.of(), List.of(), List.of());
    }

    @Test
    public void invisibleSheetHasNoButtonAndRefreshDoesNotRestartEntry() {
        var sheet = new ScoreSheet();
        assertTrue(sheet.frame(board(1, 1), 320, 240, 1000).isEmpty());
        assertTrue(sheet.frame(board(1, 1), 320, 240, 1005).isEmpty());
        var frame = sheet.frame(board(1, 1), 320, 240, 1080).orElseThrow();
        assertEquals(.5f, frame.opacity(), .0001f);
        assertEquals(.975f, frame.scale(), .0001f);
        var settled = sheet.frame(board(1, 1), 320, 240, 1160).orElseThrow();
        assertEquals(1f, settled.opacity(), 0f);
        assertEquals(1f, settled.scale(), 0f);
        assertTrue(sheet.frame(board(1, 2), 320, 240, 1200).isEmpty());
        assertTrue(sheet.frame(board(2, 2), 320, 240, 1300).isEmpty());
    }

    @Test
    public void onlyTheDrawnButtonAcceptsClicksDuringZoomAndAfterResize() {
        var sheet = new ScoreSheet();
        var board = board(1, 1);
        sheet.frame(board, 320, 240, 0);
        var moving = sheet.frame(board, 320, 240, 80).orElseThrow();
        var still = sheet.frame(board, 320, 240, 160).orElseThrow();
        // 缩放时按钮上移、两侧内收。最终位置上仍有一条空白，不能提前返回房间。
        assertTrue(moving.onReturn(160, 182));
        assertFalse(still.onReturn(160, 182));
        assertFalse(moving.onReturn(160, 203));
        assertTrue(still.onReturn(160, 203));
        assertFalse(moving.onReturn(101.5, 190));
        assertTrue(still.onReturn(101.5, 190));
        var resized = sheet.frame(board, 513, 321, 200).orElseThrow();
        assertFalse(resized.onReturn(160, 190));
        assertTrue(resized.onReturn(197, 223));
        assertTrue(resized.onReturn(314.99, 244.99));
        assertFalse(resized.onReturn(315, 235));
        assertFalse(resized.onReturn(256, 245));
    }
}
