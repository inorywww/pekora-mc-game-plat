package dev.gameplat.common.client.colorcards.tabletop.bloom;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.effect.CuboidModel;
import dev.gameplat.common.client.effect.FrameSheet;
import dev.gameplat.forge.GamePlat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.util.Optional;

/** 在资源重载时一次性解析。某一份损坏时让它单独退回像素图案，不沿用上一资源包的模型。 */
public record BloomAssets(Optional<FrameSheet> sheet, Optional<CuboidModel> wheat) {
    public static final BloomAssets EMPTY = new BloomAssets(Optional.empty(), Optional.empty());
    private static final ResourceLocation ATLAS = ResourceLocation.tryBuild(GamePlat.MOD_ID,
            "textures/effect/color_cards/bloom.png");
    private static final ResourceLocation WHEAT = ResourceLocation.tryBuild(GamePlat.MOD_ID,
            "models/effect/color_cards/wheat.json");
    private static volatile BloomAssets active = EMPTY;

    public static BloomAssets current() {
        return active;
    }

    public static void reload(ResourceProvider resources) {
        active = load(resources);
    }

    static BloomAssets load(ResourceProvider resources) {
        return new BloomAssets(sheet(resources), model(resources));
    }

    private static Optional<FrameSheet> sheet(ResourceProvider resources) {
        try (var stream = resources.open(ATLAS)) {
            var image = ImageIO.read(stream);
            if (image == null || !image.getColorModel().hasAlpha()) throw new IOException("Expected transparent PNG");
            return Optional.of(FrameSheet.grid(ATLAS, 16, 4, image.getWidth(), image.getHeight()));
        } catch (IOException | RuntimeException error) {
            LogUtils.getLogger().warn("Cannot load {}. Using pixel motifs: {}", ATLAS, error.toString());
            return Optional.empty();
        }
    }

    private static Optional<CuboidModel> model(ResourceProvider resources) {
        try (var reader = resources.openAsReader(WHEAT)) {
            return Optional.of(CuboidModel.read(reader));
        } catch (IOException | RuntimeException error) {
            LogUtils.getLogger().warn("Cannot load {}. Using pixel wheat: {}", WHEAT, error.toString());
            return Optional.empty();
        }
    }
}
