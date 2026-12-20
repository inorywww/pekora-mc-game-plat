package dev.gameplat.forge.network;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.request.LeaderboardRequest;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.LeaderboardUpdate;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.stats.ColorCardsStatsData;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.world.room.MatchPanels;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.client.RoomClientEvents;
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
public final class ColorCardsNetwork {
    // v9 的准备期快照增加一次性发牌标记，旧客户端无法解码。
    static final class Protocol {
        static final String VERSION = "9";

        static boolean accepts(String remote) {
            return VERSION.equals(remote);
        }
    }

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryBuild(GamePlat.MOD_ID, "color_cards"),
            () -> Protocol.VERSION, Protocol::accepts, Protocol::accepts);
    private static final Map<ServerPlayer, ColorCardsSnapshot> LAST = new WeakHashMap<>();

    private ColorCardsNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(ColorCardsUpdate.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ColorCardsUpdate::encode)
                .decoder(ColorCardsUpdate::decode)
                .consumerMainThread((msg, ctx) -> ClientColorCards.replace(msg.snapshot(), msg.panel()))
                .add();
        CHANNEL.messageBuilder(ColorCardsActionRequest.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ColorCardsActionRequest::encode)
                .decoder(ColorCardsActionRequest::decode)
                .consumerMainThread((request, ctx) -> {
                    var player = ctx.get().getSender();
                    if (player != null) ColorCardsSync.handleAction(player, request);
                }).add();
        CHANNEL.messageBuilder(ColorCardsManageRequest.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ColorCardsManageRequest::encode)
                .decoder(ColorCardsManageRequest::decode)
                .consumerMainThread((request, ctx) -> {
                    var player = ctx.get().getSender();
                    if (player != null) ColorCardsSync.handleManage(player, request);
                }).add();
        CHANNEL.messageBuilder(LeaderboardRequest.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder(LeaderboardRequest::encode)
                .decoder(LeaderboardRequest::decode)
                .consumerMainThread((request, ctx) -> {
                    var player = ctx.get().getSender();
                    if (player != null) sendLeaderboard(player, request);
                }).add();
        CHANNEL.messageBuilder(LeaderboardUpdate.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(LeaderboardUpdate::encode)
                .decoder(LeaderboardUpdate::decode)
                .consumerMainThread((update, ctx) -> ClientLeaderboard.receive(update))
                .add();
        CHANNEL.messageBuilder(TabletopUpdate.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TabletopUpdate::encode)
                .decoder(TabletopUpdate::decode)
                .consumerMainThread((update, ctx) ->
                        RoomClientEvents.receiveTabletop(ctx.get().getNetworkManager(), update))
                .add();
    }

    public static void requestLeaderboard() {
        CHANNEL.sendToServer(ClientLeaderboard.begin());
    }

    private static void sendLeaderboard(ServerPlayer player, LeaderboardRequest request) {
        LeaderboardUpdate reply;
        try {
            var viewer = player.getUUID();
            var board = ColorCardsStatsData.get(player.serverLevel()).leaderboard(viewer, LeaderboardUpdate.LIMIT);
            reply = LeaderboardUpdate.from(request.sequence(), viewer, board);
        } catch (RuntimeException ex) {
            com.mojang.logging.LogUtils.getLogger().error("Cannot query Four Colors leaderboard", ex);
            reply = new LeaderboardUpdate(request.sequence(), java.util.Optional.empty());
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), reply);
    }

    public static void sendAction(ColorCardsActionRequest request) {
        CHANNEL.sendToServer(request);
    }

    public static void sendManage(ColorCardsManageRequest request) {
        CHANNEL.sendToServer(request);
    }

    @SubscribeEvent
    public static void sync(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        TabletopSync.tick(event.getServer(), (player, update) ->
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), update));
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            var snapshot = ColorCardsSync.current(player);
            var panel = MatchPanels.consumePanel(player, snapshot);
            if (snapshot.isEmpty()) {
                if (LAST.remove(player) == null) continue;
            } else {
                var next = snapshot.get();
                var prev = LAST.get(player);
                if (panel == ColorCardsUpdate.Panel.KEEP && next.sameSyncState(prev)) continue;
                LAST.put(player, next);
            }
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ColorCardsUpdate(snapshot, panel));
        }
    }
}
