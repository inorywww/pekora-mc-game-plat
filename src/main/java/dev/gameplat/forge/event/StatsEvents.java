package dev.gameplat.forge.event;

import dev.gameplat.common.game.colorcards.stats.ColorCardsAccounting;
import dev.gameplat.common.game.doudizhu.stats.DoudizhuAccounting;
import dev.gameplat.common.game.texasholdem.stats.HoldemAccounting;
import dev.gameplat.forge.GamePlat;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID)
public final class StatsEvents {
    private StatsEvents() {}

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        ColorCardsAccounting.forServer(event.getServer()).retryPending();
        DoudizhuAccounting.forServer(event.getServer()).retryPending();
        HoldemAccounting.forServer(event.getServer()).retryPending();
    }
}
