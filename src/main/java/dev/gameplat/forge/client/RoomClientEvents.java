package dev.gameplat.forge.client;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.ColorCardsScreen;
import dev.gameplat.common.client.room.RoomPanel;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.common.game.colorcards.network.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.TabletopUpdate;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.table.GameChairBlock;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.ColorCardsNetwork;
import dev.gameplat.forge.network.RoomNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.Connection;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class RoomClientEvents {
    private RoomClientEvents() {}

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        ClientTabletops.connect(event.getConnection());
    }

    public static void receiveTabletop(Connection source, TabletopUpdate update) {
        var level = Minecraft.getInstance().level;
        if (level != null) ClientTabletops.receive(source, level.dimension().location(), update);
    }

    @SubscribeEvent
    public static void onWorldUnload(net.minecraftforge.event.level.LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) ClientLeaderboard.clear();
        if (event.getLevel() instanceof ClientLevel level) {
            ClientTabletops.unload(level.dimension().location());
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientTabletops.disconnect();
        ClientLeaderboard.clear();
        ClientRoom.replace(Optional.empty(), RoomUpdate.Panel.CLOSE);
        ClientColorCards.replace(Optional.empty(), ColorCardsUpdate.Panel.CLOSE);
    }

    @SubscribeEvent
    public static void onChairUse(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide || event.getEntity().isShiftKeyDown()) return;
        // 入座会转向桌子。阻止原版长按连用把同一次点击重复发送到桌面。
        if (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof GameChairBlock) {
            Minecraft.getInstance().options.keyUse.setDown(false);
        }
    }

    @SubscribeEvent
    public static void updatePanel(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.screen != null && !(mc.screen instanceof RoomPanelScreen) && !(mc.screen instanceof ColorCardsScreen)) {
            return;
        }
        boolean alive = mc.player != null && mc.level != null && mc.player.isAlive();
        boolean cardsVisible = alive && ClientColorCards.expanded()
                && (ClientColorCards.hasActiveMatch() || ClientColorCards.hasVisibleSettlement())
                && ClientColorCards.current()
                .filter(s -> s.dimension().equals(mc.level.dimension().location())).isPresent();
        if (cardsVisible) {
            if (!(mc.screen instanceof ColorCardsScreen) && mc.getOverlay() == null) {
                mc.setScreen(new ColorCardsScreen(ColorCardsNetwork::sendAction,
                        ColorCardsNetwork::sendManage, RoomNetwork::sendStopWatching));
            }
            return;
        }
        if (mc.screen instanceof ColorCardsScreen) {
            mc.setScreen(null);
        }

        boolean roomVisible = alive && ClientRoom.expanded()
                && ClientRoom.current().filter(v -> v.dimension().equals(mc.level.dimension().location())).isPresent();
        if (!roomVisible && mc.screen instanceof RoomPanelScreen) mc.setScreen(null);
        if (roomVisible && mc.screen == null && mc.getOverlay() == null) {
            mc.setScreen(new RoomPanelScreen(RoomNetwork::sendAction, RoomNetwork::sendStopWatching));
        }
    }

    @SubscribeEvent
    public static void drawReadyHint(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.screen != null || mc.getOverlay() != null || mc.options.hideGui
                || mc.player == null || mc.level == null || !mc.player.isAlive()) return;
        if (ClientColorCards.hasActiveMatch() && !ClientColorCards.expanded()) {
            ClientColorCards.current()
                    .filter(s -> s.dimension().equals(mc.level.dimension().location()))
                    .filter(s -> s.personal().isPresent())
                    .ifPresent(s -> ColorCardsScreen.drawCollapsedHint(event.getGuiGraphics(), s));
            return;
        }
        if (ClientRoom.expanded()) return;
        ClientRoom.current()
                .filter(room -> room.dimension().equals(mc.level.dimension().location()))
                .filter(room -> room.action() == RoomView.Action.CANCEL_READY)
                .ifPresent(room -> RoomPanel.drawReadyHint(event.getGuiGraphics(), room));
    }
}
