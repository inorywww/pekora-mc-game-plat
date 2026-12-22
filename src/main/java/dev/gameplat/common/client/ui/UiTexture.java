package dev.gameplat.common.client.ui;

import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/** 每个客户端只记录当前资源包中贴图是否存在，重载时正负结果一起失效。 */
public final class UiTexture {
    private static final Map<ResourceLocation, Boolean> AVAILABLE = new ConcurrentHashMap<>();

    private UiTexture() {}

    static ResourceLocation common(String name) {
        return ResourceLocation.tryBuild(GamePlat.MOD_ID, "textures/gui/common/" + name + ".png");
    }

    static boolean present(ResourceLocation id) {
        return resolve(key -> Minecraft.getInstance().getResourceManager().getResource(key).isPresent(), id).isPresent();
    }

    public static Optional<ResourceLocation> resolve(Predicate<ResourceLocation> probe, ResourceLocation id) {
        return AVAILABLE.computeIfAbsent(id, probe::test) ? Optional.of(id) : Optional.empty();
    }

    public static void clearCache() {
        AVAILABLE.clear();
    }
}
