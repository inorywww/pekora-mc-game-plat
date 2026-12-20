package dev.gameplat.common.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;
import java.util.function.Function;

/** 房间和对局共用原版皮肤查询。按当前操作者读取，避免换人后席位留着旧皮肤。 */
public final class PlayerPortrait {
    private PlayerPortrait() {}

    public static void draw(GuiGraphics g, UUID player, int x, int y, int size) {
        PlayerFaceRenderer.draw(g, resolve(player, PlayerPortrait::onlineSkin), x, y, size);
    }

    static ResourceLocation resolve(UUID player, Function<UUID, ResourceLocation> lookup) {
        var skin = lookup.apply(player);
        return skin != null ? skin : DefaultPlayerSkin.getDefaultSkin(player);
    }

    private static ResourceLocation onlineSkin(UUID id) {
        var connection = Minecraft.getInstance().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(id);
        return info == null ? null : info.getSkinLocation();
    }
}
