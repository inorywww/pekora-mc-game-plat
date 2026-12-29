package dev.gameplat.forge.client;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.doudizhu.DoudizhuClient;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.ClientboundHandlers;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientNetworkRegistration {
    private ClientNetworkRegistration() {}

    @SubscribeEvent
    public static void register(FMLClientSetupEvent event) {
        ClientboundHandlers.install(new ClientboundHandlers(
                update -> ClientRoom.replace(update.view(), update.panel()),
                (source, delivery) -> {
                    var mc = Minecraft.getInstance();
                    if (mc.getConnection() == null || mc.getConnection().getConnection() != source || mc.level == null) return;
                    var dimension = mc.level.dimension().location();
                    if (delivery.update().snapshot().filter(s -> !dimension.equals(s.dimension())).isPresent()
                            || delivery.update().management().filter(m -> !dimension.equals(m.dimension())).isPresent()) return;
                    ClientColorCards.receive(delivery, net.minecraft.Util.getMillis());
                },
                ClientLeaderboard::receive,
                ClientLeaderboard::receivePoker,
                ClientLeaderboard::receiveHoldem,
                (source, update) -> {
                    // 应用消息时再检查连接与维度，切换世界后不能把旧桌面带入新世界。
                    var level = Minecraft.getInstance().level;
                    if (level != null) ClientTabletops.receive(source, level.dimension().location(), update);
                },
                (source, update) -> {
                    var mc = Minecraft.getInstance();
                    if (mc.getConnection() == null || mc.getConnection().getConnection() != source || mc.level == null) return;
                    if (update.view().filter(v -> !v.board().dimension().equals(mc.level.dimension().location())).isEmpty()) {
                        DoudizhuClient.accept(update);
                    }
                },
                (source, update) -> {
                    var mc = Minecraft.getInstance();
                    if (mc.getConnection() != null && mc.getConnection().getConnection() == source
                            && mc.level != null && update.dimension().equals(mc.level.dimension().location())) {
                        DoudizhuClient.acceptTable(update);
                    }
                },
                (source, update) -> {
                    var mc = Minecraft.getInstance();
                    if (mc.getConnection() == null || mc.getConnection().getConnection() != source || mc.level == null) return;
                    if (update.state().filter(s -> !s.dimension().equals(mc.level.dimension().location())).isEmpty()) {
                        HoldemClient.receive(update);
                    }
                },
                (source, update) -> {
                    var mc = Minecraft.getInstance();
                    if (mc.getConnection() != null && mc.getConnection().getConnection() == source
                            && mc.level != null && update.dimension().equals(mc.level.dimension().location())) {
                        HoldemClient.table(update);
                    }
                }));
    }
}
