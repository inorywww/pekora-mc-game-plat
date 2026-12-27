package dev.gameplat.forge.network;

import dev.gameplat.common.network.ReadyRequest;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.network.StartRequest;
import dev.gameplat.common.network.StopWatchingRequest;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.forge.GamePlat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID)
public final class RoomNetwork {
    static final class Protocol {
        // v9 扩展为八个椅位，旧端无法显示角座。
        static final String VERSION = "9";

        static boolean accepts(String remote) {
            return VERSION.equals(remote);
        }
    }

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryBuild(GamePlat.MOD_ID, "room"),
            () -> Protocol.VERSION, Protocol::accepts, Protocol::accepts);
    private static final Map<ServerPlayer, RoomView> LAST = new WeakHashMap<>();

    private RoomNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(RoomUpdate.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RoomUpdate::encode)
                .decoder(RoomUpdate::decode)
                .consumerMainThread((message, context) -> ClientboundHandlers.current().room().accept(message))
                .add();
        CHANNEL.messageBuilder(ReadyRequest.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ReadyRequest::encode)
                .decoder(ReadyRequest::decode)
                .consumerMainThread((request, context) -> {
                    var player = context.get().getSender();
                    if (player != null) RoomViews.handleReady(player, request);
                }).add();
        CHANNEL.messageBuilder(StartRequest.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(StartRequest::encode)
                .decoder(StartRequest::decode)
                .consumerMainThread((request, context) -> {
                    var player = context.get().getSender();
                    if (player != null) RoomViews.handleStart(player, request);
                }).add();
        CHANNEL.messageBuilder(StopWatchingRequest.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder(StopWatchingRequest::encode)
                .decoder(StopWatchingRequest::decode)
                .consumerMainThread((request, context) -> {
                    var player = context.get().getSender();
                    if (player != null) RoomViews.stopWatching(player);
                }).add();
    }

    public static void sendStopWatching() {
        CHANNEL.sendToServer(StopWatchingRequest.INSTANCE);
    }

    public static void sendAction(RoomView view) {
        sendAction(view, false);
    }

    public static void sendAction(RoomView view, boolean fill) {
        if (fill) {
            StartRequest.from(view, true).ifPresent(CHANNEL::sendToServer);
            return;
        }
        switch (view.action()) {
            case READY, CANCEL_READY -> ReadyRequest.from(view).ifPresent(CHANNEL::sendToServer);
            case START -> StartRequest.from(view).ifPresent(CHANNEL::sendToServer);
            case NONE, START_ACCEPTED, FILL_ONLY, NEED_CHAIRS -> { }
        }
    }

    @SubscribeEvent
    public static void sync(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            var view = RoomViews.current(player);
            var panel = RoomViews.consumePanel(player, view);
            // 主动重开时即使内容相同也要回包；普通更新不能强制打开已收起的面板。
            if (view.isEmpty()) {
                if (LAST.remove(player) == null) continue;
            } else {
                if (panel == RoomUpdate.Panel.KEEP && view.get().equals(LAST.get(player))) continue;
                LAST.put(player, view.get());
            }
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RoomUpdate(view, panel));
        }
    }
}
