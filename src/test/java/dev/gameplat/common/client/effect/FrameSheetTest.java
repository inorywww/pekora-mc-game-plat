package dev.gameplat.common.client.effect;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import static org.junit.Assert.*;

public class FrameSheetTest {
    private static final ResourceLocation TEXTURE = ResourceLocation.tryBuild("test", "frames.png");
    private static final FrameSheet SHEET = FrameSheet.grid(TEXTURE, 4, 2, 32, 16);

    @Test
    public void gridNeedsWholeSquareCellsWithRoomForHalfPixelInsets() {
        assertEquals(8, SHEET.cellSize());
        assertEquals(2, FrameSheet.grid(TEXTURE, 1, 1, 2, 2).cellSize());
        assertThrows(IllegalArgumentException.class, () -> FrameSheet.grid(TEXTURE, 0, 2, 32, 16));
        assertThrows(IllegalArgumentException.class, () -> FrameSheet.grid(TEXTURE, 4, 0, 32, 16));
        assertThrows(IllegalArgumentException.class, () -> FrameSheet.grid(TEXTURE, 4, 2, 33, 16));
        assertThrows(IllegalArgumentException.class, () -> FrameSheet.grid(TEXTURE, 4, 2, 32, 17));
        assertThrows(IllegalArgumentException.class, () -> FrameSheet.grid(TEXTURE, 4, 2, 32, 8));
        assertThrows(IllegalArgumentException.class, () -> FrameSheet.grid(TEXTURE, 4, 2, 4, 2));
        assertThrows(IllegalArgumentException.class, () -> new FrameSheet(null, 4, 2, 8));
    }

    @Test
    public void independentClocksSelectExactFrameBoundariesAndHoldLastFrame() {
        assertEquals(0, SHEET.column(-1));
        assertEquals(0, SHEET.column(Math.nextDown(.25f)));
        assertEquals(1, SHEET.column(.25f));
        assertEquals(3, SHEET.column(1));
        assertEquals(3, SHEET.column(2));
        assertEquals(2, SHEET.column(.5f));
        assertEquals(0, SHEET.column(0));
    }

    @Test
    public void quadsStayCenteredAndSampleOnlyInsideTheirOwnCell() {
        var out = new BufferBuilder(256);
        var pose = new PoseStack().last();
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        SHEET.draw(pose, out, 0, 1, .5f, 4, 2, 0xFFFFFFFF);
        SHEET.draw(pose, out, 0, 0, 0, 4, 2, 0xFFFFFFFF);
        var mesh = out.end();
        try {
            assertEquals(8, mesh.drawState().vertexCount());
            var bytes = mesh.vertexBuffer();
            for (int i = 0; i < 8; i++) {
                int offset = i * DefaultVertexFormat.NEW_ENTITY.getVertexSize();
                boolean left = i % 4 == 0 || i % 4 == 3;
                boolean top = i % 4 >= 2;
                assertEquals(left ? -2 : 2, bytes.getFloat(offset), 0);
                assertEquals(top ? 1 : -1, bytes.getFloat(offset + 4), 0);
                assertEquals(0, bytes.getFloat(offset + 8), 0);
                // NEW_ENTITY 的 UV0 紧跟位置、颜色。换回像素，检查边缘缩进和 Y 轴方向。
                assertEquals((i < 4 ? 16 : 0) + (left ? .5 : 7.5), bytes.getFloat(offset + 16) * 32, 0);
                assertEquals((i < 4 ? 8 : 0) + (top ? .5 : 7.5), bytes.getFloat(offset + 20) * 16, 0);
            }
        } finally {
            mesh.release();
        }
    }

    @Test
    public void invalidRowsAreRejectedAndInvisibleQuadsEmitNothing() {
        var out = new BufferBuilder(256);
        var pose = new PoseStack().last();
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        assertThrows(IllegalArgumentException.class, () -> SHEET.draw(pose, out, 0, -1, 0, 1, 1, -1));
        assertThrows(IllegalArgumentException.class, () -> SHEET.draw(pose, out, 0, 2, 0, 1, 1, -1));
        SHEET.draw(pose, out, 0, 0, 0, 0, 1, -1);
        SHEET.draw(pose, out, 0, 0, 0, 1, -1, -1);
        SHEET.draw(pose, out, 0, 0, 0, 1, 1, 0x00FFFFFF);
        assertNull(out.endOrDiscardIfEmpty());
    }
}
