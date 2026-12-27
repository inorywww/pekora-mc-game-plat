package dev.gameplat.common.client.colorcards.tabletop.bloom;

import dev.gameplat.common.client.effect.FrameSheet;
import dev.gameplat.forge.GamePlat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;

import static org.junit.Assert.*;

public class BloomAssetsTest {
    private static final ResourceLocation ATLAS = ResourceLocation.tryBuild(GamePlat.MOD_ID,
            "textures/effect/color_cards/bloom.png");
    private static final ResourceLocation WHEAT = ResourceLocation.tryBuild(GamePlat.MOD_ID,
            "models/effect/color_cards/wheat.json");
    private static final PathPackResources PACK = new PathPackResources("test", Path.of("src/main/resources"), true);

    private static byte[] bundled(ResourceLocation id) throws IOException {
        try (var stream = BloomAssetsTest.class.getResourceAsStream("/assets/" + id.getNamespace() + "/" + id.getPath())) {
            assertNotNull(id.toString(), stream);
            return stream.readAllBytes();
        }
    }

    private static ResourceProvider pack(byte[] atlas, byte[] wheat) {
        var files = new HashMap<ResourceLocation, Resource>();
        if (atlas != null) files.put(ATLAS, new Resource(PACK, () -> new ByteArrayInputStream(atlas)));
        if (wheat != null) files.put(WHEAT, new Resource(PACK, () -> new ByteArrayInputStream(wheat)));
        return ResourceProvider.fromMap(files);
    }

    private static byte[] png(int width, int height, int type) throws IOException {
        var out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(width, height, type), "png", out));
        return out.toByteArray();
    }

    @Test
    public void bundledModelAndEveryAnimationRowLoadFromTheShippedResources() throws IOException {
        byte[] atlas = bundled(ATLAS);
        var assets = BloomAssets.load(pack(atlas, bundled(WHEAT)));
        assertTrue(assets.wheat().isPresent());
        var sheet = assets.sheet().orElseThrow();
        assertEquals(new FrameSheet(ATLAS, 16, BloomCanvas.Icon.values().length, 48), sheet);
        var image = ImageIO.read(new ByteArrayInputStream(atlas));
        int size = sheet.cellSize();
        var firstFrames = new HashSet<Integer>();
        for (int row = 0; row < sheet.rows(); row++) {
            var frames = new HashSet<Integer>();
            for (int col = 0; col < sheet.columns(); col++) {
                int[] pixels = image.getRGB(col * size, row * size, size, size, null, 0, size);
                assertTrue(Arrays.stream(pixels).anyMatch(p -> (p >>> 24) > 0));
                assertTrue(Arrays.stream(pixels).anyMatch(p -> (p >>> 24) == 0));
                frames.add(Arrays.hashCode(pixels));
                if (col == 0) assertTrue(firstFrames.add(Arrays.hashCode(pixels)));
            }
            assertTrue("Static animation row " + row, frames.size() > 1);
        }
    }

    @Test
    public void missingOrMalformedSheetPreservesTheModel() throws IOException {
        var model = bundled(WHEAT);
        for (byte[] broken : new byte[][]{null, new byte[]{1, 2, 3},
                png(64, 16, BufferedImage.TYPE_INT_RGB), png(64, 15, BufferedImage.TYPE_INT_ARGB)}) {
            var loaded = BloomAssets.load(pack(broken, model));
            assertTrue(loaded.sheet().isEmpty());
            assertTrue(loaded.wheat().isPresent());
        }
    }

    @Test
    public void missingTruncatedOrEmptyModelPreservesTheSheet() throws IOException {
        var atlas = bundled(ATLAS);
        for (byte[] broken : new byte[][]{null, "{".getBytes(StandardCharsets.UTF_8),
                "{\"cuboids\":[]}".getBytes(StandardCharsets.UTF_8)}) {
            var loaded = BloomAssets.load(pack(atlas, broken));
            assertTrue(loaded.sheet().isPresent());
            assertTrue(loaded.wheat().isEmpty());
        }
    }

    @Test
    public void reloadDiscardsStaleAssetsAndRecoversWhenRestored() throws IOException {
        var defaults = pack(bundled(ATLAS), bundled(WHEAT));
        var empty = pack(null, null);
        try {
            BloomAssets.reload(defaults);
            var first = BloomAssets.current();
            assertTrue(first.wheat().isPresent());
            assertEquals(48, first.sheet().orElseThrow().cellSize());
            BloomAssets.reload(pack(png(64, 16, BufferedImage.TYPE_INT_ARGB), new byte[0]));
            assertEquals(4, BloomAssets.current().sheet().orElseThrow().cellSize());
            assertTrue(BloomAssets.current().wheat().isEmpty());
            BloomAssets.reload(empty);
            assertEquals(BloomAssets.EMPTY, BloomAssets.current());
            BloomAssets.reload(defaults);
            assertEquals(first.sheet(), BloomAssets.current().sheet());
            assertNotSame(first.wheat().orElseThrow(), BloomAssets.current().wheat().orElseThrow());
        } finally {
            BloomAssets.reload(empty);
        }
    }
}
