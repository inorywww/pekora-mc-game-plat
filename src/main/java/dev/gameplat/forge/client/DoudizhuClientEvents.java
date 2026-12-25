package dev.gameplat.forge.client;

import dev.gameplat.common.client.doudizhu.DoudizhuClient;
import dev.gameplat.common.client.doudizhu.DoudizhuScreen;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.DoudizhuNetwork;
import dev.gameplat.common.client.doudizhu.audio.PokerAudio;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class DoudizhuClientEvents {
    private DoudizhuClientEvents() {}

    @SubscribeEvent
    public static void update(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        PokerAudio.tick(mc, Util.getMillis());
        DoudizhuClient.checkFocus(mc);
        if (mc.screen != null && !(mc.screen instanceof DoudizhuScreen)
                && !(mc.screen instanceof RoomPanelScreen)) return;
        if (!mc.isWindowActive() || mc.getOverlay() != null) return;
        if (DoudizhuClient.wantsScreen(mc)) {
            if (!(mc.screen instanceof DoudizhuScreen)) {
                mc.setScreen(new DoudizhuScreen(DoudizhuNetwork::send, DoudizhuNetwork::manage));
            }
        } else if (mc.screen instanceof DoudizhuScreen) {
            mc.setScreen(null);
        }
    }

    @SubscribeEvent
    public static void draw(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.screen == null && mc.getOverlay() == null && !mc.options.hideGui) {
            // Post 时 Forge 已累加本帧的生命、护甲、饥饿和氧气栏。创造模式只需避开快捷栏。
            int hudHeight = 0;
            if (mc.gameMode != null && mc.gameMode.canHurtPlayer()) {
                hudHeight = mc.gui instanceof ForgeGui gui ? Math.max(gui.leftHeight, gui.rightHeight) : 52;
            }
            DoudizhuClient.drawWaiting(mc, event.getGuiGraphics(), hudHeight);
        }
    }

    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel level) DoudizhuClient.unload(level.dimension().location());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        DoudizhuClient.disconnect();
    }
}
