package dev.gameplat.common.client.colorcards.tabletop.weather;

import com.mojang.logging.LogUtils;
import dev.gameplat.forge.GamePlat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.util.Optional;

/** 装饰资源可以独立替换。远层和头顶图集分别回退到几何云，近层缺失时只省略碎云。 */
public record StormTextures(Optional<ResourceLocation> banks, Optional<ResourceLocation> scud,
                            Optional<ResourceLocation> billow) {
    private static volatile StormTextures active = new StormTextures(Optional.empty(), Optional.empty(), Optional.empty());

    public static void reload(ResourceProvider resources) {
        active = load(resources);
    }

    public static StormTextures current() {
        return active;
    }

    static StormTextures load(ResourceProvider resources) {
        return new StormTextures(texture(resources, "banks", 4), texture(resources, "scud", 4),
                texture(resources, "billow", 1));
    }

    private static Optional<ResourceLocation> texture(ResourceProvider resources, String name, int aspect) {
        var id = ResourceLocation.tryBuild(GamePlat.MOD_ID, "textures/effect/color_cards/storm_" + name + ".png");
        try (var stream = resources.open(id)) {
            var image = ImageIO.read(stream);
            if (image == null || !image.getColorModel().hasAlpha() || image.getWidth() != aspect * image.getHeight()
                    || aspect == 1 && (image.getWidth() < 8 || image.getWidth() % 2 != 0)) {
                throw new IOException("Expected RGBA texture, aspect " + aspect + ":1");
            }
            return Optional.of(id);
        } catch (IOException | RuntimeException error) {
            LogUtils.getLogger().warn("Cannot load storm layer {}: {}", id, error.toString());
            return Optional.empty();
        }
    }
}
