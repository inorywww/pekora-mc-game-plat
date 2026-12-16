package dev.gameplat.devpair;

import com.mojang.logging.LogUtils;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.net.InetSocketAddress;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class PairLogin {
    private static int connectingTicks;

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(Minecraft.getInstance().screen instanceof ConnectScreen screen)) {
            connectingTicks = 0;
            return;
        }
        // 首次登录偶发收包停滞。只在同一连接上请求一次读取，不重发登录包。
        if (++connectingTicks != 60) return;
        try {
            // 开发映射中 ConnectScreen 没有公开当前登录连接。
            var field = ConnectScreen.class.getDeclaredField("connection");
            if (!field.trySetAccessible()) return;
            var connection = (Connection) field.get(screen);
            if (connection == null || !connection.isConnected() || connection.getAverageReceivedPackets() != 0) return;
            var channel = connection.channel();
            if (!(channel.remoteAddress() instanceof InetSocketAddress peer)
                    || !peer.getAddress().isLoopbackAddress() || peer.getPort() != 25566) return;
            channel.eventLoop().execute(() -> {
                if (channel.isActive() && channel.config().isAutoRead()
                        && channel.attr(Connection.ATTRIBUTE_PROTOCOL).get() == ConnectionProtocol.LOGIN) {
                    LogUtils.getLogger().info("Pair login: requesting read on existing channel");
                    channel.read();
                }
            });
        } catch (ReflectiveOperationException ex) {
            LogUtils.getLogger().warn("Cannot inspect local pair login", ex);
        }
    }
}
