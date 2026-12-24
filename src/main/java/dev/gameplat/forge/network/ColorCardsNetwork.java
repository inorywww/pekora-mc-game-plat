package dev.gameplat.forge.network;

import dev.gameplat.common.game.colorcards.network.request.CardRefresh;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.request.LeaderboardRequest;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.LeaderboardUpdate;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.stats.ColorCardsStatsData;
import dev.gameplat.common.game.colorcards.sync.CardUpdates;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.world.room.MatchPanels;
import dev.gameplat.forge.GamePlat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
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
    static final class Protocol {
        // v15 在退订包中增加可选的旁观结果，旧端无法安全解码。
        static final String VERSION = "15";

        static boolean accepts(String remote) {
            return VERSION.equals(remote);
        }
    }

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryBuild(GamePlat.MOD_ID, "color_cards"),
            () -> Protocol.VERSION, Protocol::accepts, Protocol::accepts);
    private static final Map<ServerPlayer, ColorCardsSnapshot> LAST = new WeakHashMap<>();

    private static final Map<ServerGamePacketListenerImpl, Long> SEQUENCES = new WeakHashMap<>();

    private static final Map<ServerGamePacketListenerImpl, Long> REFRESH_AFTER = new WeakHashMap<>();

    private ColorCardsNetwork() {}

    private static void deliver(ServerPlayer player, long attempt, CardDelivery.Result result, ColorCardsUpdate update) {
        long sequence = SEQUENCES.merge(player.connection, 1L, Long::sum);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CardDelivery(sequence, attempt, result, update));
    }

    private static void reply(ServerPlayer player, long attempt, CardDelivery.Result result) {
        // 只重新投影发送者当前有权查看的桌子，绝不按请求里的桌号查私牌。
        var current = ColorCardsSync.current(player);
        deliver(player, attempt, result, CardUpdates.reply(current, player.getUUID(), player.isPassenger()));
    }

    public static void register() {
        CHANNEL.messageBuilder(CardDelivery.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CardDelivery::encode)
                .decoder(CardDelivery::decode)
                .consumerMainThread((msg, ctx) -> ClientboundHandlers.current().cards().accept(ctx.get().getNetworkManager(), msg))
                .add();
        CHANNEL.messageBuilder(ColorCardsActionRequest.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ColorCardsActionRequest::encode)
                .decoder(ColorCardsActionRequest::decode)
                .consumerMainThread((request, ctx) -> {
                    var player = ctx.get().getSender();
                    if (player == null) return;
                    boolean accepted = ColorCardsSync.handleAction(player, request);
                    if (request.attempt() > 0) reply(player, request.attempt(),
                            accepted ? CardDelivery.Result.ACCEPTED : CardDelivery.Result.REJECTED);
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
                .consumerMainThread((update, ctx) -> ClientboundHandlers.current().leaderboard().accept(update))
                .add();
        CHANNEL.messageBuilder(TabletopUpdate.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TabletopUpdate::encode)
                .decoder(TabletopUpdate::decode)
                .consumerMainThread((update, ctx) ->
                        ClientboundHandlers.current().tabletop().accept(ctx.get().getNetworkManager(), update))
                .add();
        CHANNEL.messageBuilder(CardRefresh.class, 6, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CardRefresh::encode)
                .decoder(CardRefresh::decode)
                .consumerMainThread((request, ctx) -> {
                    var player = ctx.get().getSender();
                    if (player == null) return;
                    long now = net.minecraft.Util.getMillis();
                    if (now < REFRESH_AFTER.getOrDefault(player.connection, Long.MIN_VALUE)) return;
                    REFRESH_AFTER.put(player.connection, now + 2000);
                    reply(player, request.attempt(), CardDelivery.Result.REFRESHED);
                }).add();
    }

    public static void refresh(CardRefresh request) {
        CHANNEL.sendToServer(request);
    }

    public static void requestLeaderboard(LeaderboardRequest request) {
        CHANNEL.sendToServer(request);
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
            var next = CardUpdates.next(snapshot, LAST.get(player), panel, player.getUUID(), player.isPassenger());
            // 服务端立即撤销订阅，提示只在本地淡出，不用延迟退订包误关新桌。
            if (!player.isPassenger() && snapshot.filter(s -> s.settlement().isPresent()).isPresent()) {
                RoomViews.stopWatching(player);
            }
            if (next.isEmpty()) continue;
            var update = next.get();
            if (update.snapshot().isEmpty()) LAST.remove(player);
            else LAST.put(player, update.snapshot().get());
            deliver(player, 0, CardDelivery.Result.UPDATE, update);
        }
    }
}
