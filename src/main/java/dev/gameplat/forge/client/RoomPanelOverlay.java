package dev.gameplat.forge.client;

import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.room.RoomPanel;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class RoomPanelOverlay {
    private RoomPanelOverlay() {}

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.screen != null || mc.options.hideGui) return;
        ClientRoom.current().ifPresent(room -> RoomPanel.draw(event.getGuiGraphics(), room));
    }
}
