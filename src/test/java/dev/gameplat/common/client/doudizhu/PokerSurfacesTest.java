package dev.gameplat.common.client.doudizhu;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.gameplat.common.client.ui.UiTexture;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.*;

public class PokerSurfacesTest {
    private static final int STRIDE = DefaultVertexFormat.NEW_ENTITY.getVertexSize();

    @Before
    @After
    public void clear() {
        UiTexture.clearCache();
    }

    @Test
    public void hiddenAndBackAreResolvedIndependentlyAndReloadDropsHitsAndMisses() {
        assertTrue(PokerSurfaces.hidden(id -> false).isEmpty());
        var back = PokerSurfaces.back(id -> true).orElseThrow();
        assertEquals("textures/gui/doudizhu/cards/back.png", back.getPath());
        assertTrue(PokerSurfaces.hidden(id -> true).isEmpty());
        assertTrue(PokerSurfaces.back(id -> false).isPresent());
        UiTexture.clearCache();
        assertEquals("textures/gui/doudizhu/cards/hidden.png", PokerSurfaces.hidden(id -> true).orElseThrow().getPath());
        assertTrue(PokerSurfaces.back(id -> false).isEmpty());
    }

    @Test
    public void allFourSidesShowOnlyHiddenToHolderAndBackToCenterWithClearance() {
        var seat = new DoudizhuBoard.Seat(0, 0, "A", 20, false, false, -1, "", List.of(), false, "SEATED");
        var back = PokerSurfaces.back(id -> true);
        var hidden = PokerSurfaces.hidden(id -> true);
        for (var side : Direction.Plane.HORIZONTAL) {
            var outward = new Vector3f(side.getStepX(), 0, side.getStepZ());
            for (var card : DoudizhuRenderer.fan(seat, -1)) {
                var pose = new PoseStack();
                DoudizhuRenderer.orient(pose, side);
                card.apply(pose);
                var builder = builder();
                var images = new ArrayList<ResourceLocation>();
                PokerSurfaces.standing(pose, image -> {
                    images.add(image);
                    return builder;
                }, 0, 0, back, hidden);
                var mesh = builder.end();
                try {
                    assertEquals(List.of(back.orElseThrow(), hidden.orElseThrow()), images);
                    assertEquals(8, mesh.drawState().vertexCount());
                    var bytes = mesh.vertexBuffer();
                    for (int i = 0; i < 8; i++) {
                        var point = vertex(bytes, i);
                        assertTrue(point.y >= -1e-6 && point.y < .4);
                        assertTrue(point.dot(outward) > 1 && point.dot(outward) < 1.4);
                    }
                    assertTrue(normal(bytes, 0).dot(outward) < -.98);
                    assertTrue(normal(bytes, 4).dot(outward) > .98);
                } finally {
                    mesh.release();
                }
            }
        }
    }

    @Test
    public void fallbackUsesBlueAndCreamAndTexturedHistoryIsDarkerThanTarget() {
        var builder = builder();
        var pose = new PoseStack();
        PokerSurfaces.standing(pose, image -> {
            assertEquals(PokerSurfaces.WHITE, image);
            return builder;
        }, 0, 0, Optional.empty(), Optional.empty());
        for (boolean active : new boolean[]{true, false}) {
            PokerSurfaces.surface(pose.last(), image -> builder, 0, 0,
                    Optional.of(PokerSurfaces.WHITE), PokerSurfaces.CREAM, active);
        }
        var mesh = builder.end();
        try {
            var bytes = mesh.vertexBuffer();
            assertEquals(PokerSurfaces.BLUE, color(bytes, 0));
            assertEquals(PokerSurfaces.CREAM, color(bytes, 4));
            assertEquals(0xFFFFFFFF, color(bytes, 8));
            assertEquals(0xFF9F9F9F, color(bytes, 12));
        } finally {
            mesh.release();
        }
    }

    @Test
    public void missingCardsKeepTheSameNarrowCornersInHudAndWorld() {
        var ten = PokerCard.fromId("hearts_10");
        assertEquals(new PokerFace.Corner("10", "♥"), PokerFace.resolve(ten, id -> false).corner(ten));
        var joker = PokerCard.fromId("big_joker");
        assertEquals(new PokerFace.Corner("大", "王"),
                new PokerFace(Optional.empty(), Component.literal("大王"), 0).corner(joker));
        assertEquals(new PokerFace.Corner("B", "J"),
                new PokerFace(Optional.empty(), Component.literal("Big Joker"), 0).corner(joker));
    }

    private static BufferBuilder builder() {
        var builder = new BufferBuilder(2048);
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        return builder;
    }

    private static int color(ByteBuffer bytes, int index) {
        int offset = index * STRIDE + 12;
        return (bytes.get(offset + 3) & 255) << 24 | (bytes.get(offset) & 255) << 16
                | (bytes.get(offset + 1) & 255) << 8 | (bytes.get(offset + 2) & 255);
    }

    private static Vector3f vertex(ByteBuffer bytes, int index) {
        int offset = index * STRIDE;
        return new Vector3f(bytes.getFloat(offset), bytes.getFloat(offset + 4), bytes.getFloat(offset + 8));
    }

    private static Vector3f normal(ByteBuffer bytes, int index) {
        var a = vertex(bytes, index);
        return vertex(bytes, index + 1).sub(a).cross(vertex(bytes, index + 2).sub(a)).normalize();
    }
}
