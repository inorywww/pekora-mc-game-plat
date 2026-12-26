package dev.gameplat.common.client.computer;

import dev.gameplat.engine.control.ComputerAppearance;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** 头像与桌边模型共用原版资源。只识别固定的电脑公开名，不把玩家名拼入资源路径。 */
public record ComputerPortrait(ComputerAppearance appearance, List<ResourceLocation> textures,
                               int sheetHeight, int offset, int width, int height) {
    private static final Map<String, ComputerPortrait> FACES = Arrays.stream(ComputerAppearance.values())
            .collect(Collectors.toUnmodifiableMap(ComputerAppearance::publicName, ComputerPortrait::create));

    static ComputerPortrait of(ComputerAppearance appearance) {
        return FACES.get(appearance.publicName());
    }

    private static ComputerPortrait create(ComputerAppearance appearance) {
        // 头部正面在原版 UV 展开图上从头部深度处开始。区域尺寸按模型像素计算。
        return switch (appearance) {
            case VILLAGER -> new ComputerPortrait(appearance, 64, 8, 8, 10, "villager/villager", "villager/type/plains");
            case PIGLIN -> new ComputerPortrait(appearance, 64, 8, 10, 8, "piglin/piglin");
            case ZOMBIE -> new ComputerPortrait(appearance, 64, 8, 8, 8, "zombie/zombie");
            case SKELETON -> new ComputerPortrait(appearance, 32, 8, 8, 8, "skeleton/skeleton");
            case CAT -> new ComputerPortrait(appearance, 32, 5, 5, 4, "cat/tabby");
            case WOLF -> new ComputerPortrait(appearance, 32, 4, 6, 6, "wolf/wolf");
            case CREEPER -> new ComputerPortrait(appearance, 32, 8, 8, 8, "creeper/creeper");
        };
    }

    private ComputerPortrait(ComputerAppearance appearance, int sheetHeight, int offset, int width, int height,
                             String... paths) {
        this(appearance, Arrays.stream(paths)
                .map(path -> ResourceLocation.tryParse("minecraft:textures/entity/" + path + ".png")).toList(),
                sheetHeight, offset, width, height);
    }

    public static String label(String name) {
        var face = FACES.get(name);
        return face == null ? name : "CPU " + face.species();
    }

    /** 结算行已有生物头像。只对完整匹配的电脑标识省略前缀。 */
    public static String settlementLabel(String name) {
        var face = FACES.get(name);
        return face == null ? name : face.species();
    }

    private String species() {
        return Component.translatable("entity.minecraft." + appearance.name().toLowerCase(Locale.ROOT)).getString();
    }

    public static boolean draw(GuiGraphics graphics, String name, int x, int y, int size) {
        var face = FACES.get(name);
        if (face == null) return false;
        graphics.blit(face.textures.get(0), x, y, size, size, face.offset, face.offset,
                face.width, face.height, 64, face.sheetHeight);
        return true;
    }
}
