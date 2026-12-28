package dev.gameplat.forge.client;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.audio.CardAudio;
import dev.gameplat.common.client.colorcards.screen.OutsideManagementScreen;
import dev.gameplat.common.client.doudizhu.DoudizhuClient;
import dev.gameplat.common.client.doudizhu.audio.PokerAudio;
import dev.gameplat.common.client.input.TablePresentation.Layer;
import dev.gameplat.common.client.room.RoomPanel;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.seat.GameChairBlock;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableSpaceBlock;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.ColorCardsNetwork;
import dev.gameplat.forge.network.DoudizhuNetwork;
import dev.gameplat.forge.network.RoomNetwork;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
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

    @SubscribeEvent
    public static void onWorldUnload(net.minecraftforge.event.level.LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) ClientLeaderboard.clear();
        if (event.getLevel() instanceof ClientLevel level) {
            var dimension = level.dimension().location();
            CardAudio.clear(Minecraft.getInstance().getSoundManager());
            ClientTabletops.unload(dimension);
            ClientColorCards.unload(dimension);
            DoudizhuClient.unload(dimension);
            if (ClientRoom.current().filter(room -> room.dimension().equals(dimension)).isPresent()) {
                ClientRoom.replace(Optional.empty(), RoomUpdate.Panel.CLOSE);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        CardAudio.clear(Minecraft.getInstance().getSoundManager());
        ClientTabletops.disconnect();
        ClientLeaderboard.clear();
        ClientRoom.replace(Optional.empty(), RoomUpdate.Panel.CLOSE);
        ClientColorCards.disconnect();
        DoudizhuClient.disconnect();
    }

    @SubscribeEvent
    public static void onFurnitureUse(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide) return;
        // 入座会转向桌子。阻止原版长按连用把同一次点击重复发送到桌面。
        var block = event.getLevel().getBlockState(event.getPos()).getBlock();
        var player = event.getEntity();
        boolean table = block instanceof TableBlock || block instanceof TableSpaceBlock;
        if (player.isShiftKeyDown() && (!table || !player.getMainHandItem().isEmpty()
                || !player.getOffhandItem().isEmpty())) return;
        if (block instanceof GameChairBlock || table) {
            CardWorldInput.consumeFurnitureUse(Minecraft.getInstance());
        }
    }

    @SubscribeEvent
    public static void updatePanel(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        CardAudio.tick(mc, Util.getMillis());
        PokerAudio.tick(mc, Util.getMillis());
        DoudizhuClient.checkFocus(mc);
        OutsideManagementScreen.sync(mc, ColorCardsNetwork::sendManage);
        // 背包和聊天只接管输入，不中断已有请求的状态核对。
        if (mc.level != null && mc.player != null && mc.getConnection() != null) {
            ClientColorCards.pollRefresh(Util.getMillis()).ifPresent(ColorCardsNetwork::refresh);
        }
        CardScreens.sync(mc, () -> new RoomPanelScreen(RoomNetwork::sendAction, RoomNetwork::sendStopWatching,
                room -> {
                    if (RoomPanel.isPoker(room)) DoudizhuNetwork.requestLeaderboard(ClientLeaderboard.beginPoker());
                    else ColorCardsNetwork.requestLeaderboard(ClientLeaderboard.begin());
                }));
    }

    @SubscribeEvent
    public static void drawReadyHint(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.screen != null || mc.getOverlay() != null || mc.options.hideGui
                || mc.player == null || mc.level == null || !mc.player.isAlive()) return;
        var display = CardScreens.current(mc);
        if (display.layer() == Layer.HUD) {
            CardScreens.drawHud(mc, event.getGuiGraphics(), display);
            return;
        }
        if (display.layer() != Layer.WORLD) return;
        // Esc 立即释放鼠标。收起动效只借用当前房间快照，不在其他界面上方继续绘制。
        float opacity = ClientRoom.closingOpacity(Util.getMillis());
        if (opacity > 0) {
            ClientRoom.current().ifPresent(room -> RoomPanel.drawClosing(event.getGuiGraphics(), room, opacity));
        }
        ClientRoom.current()
                .filter(room -> room.dimension().equals(mc.level.dimension().location()))
                .filter(room -> room.action() == RoomView.Action.CANCEL_READY)
                .ifPresent(room -> RoomPanel.drawReadyHint(event.getGuiGraphics(), room));
    }
}
