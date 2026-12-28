package dev.gameplat.forge;

import com.mojang.logging.LogUtils;
import dev.gameplat.engine.registry.BuiltInGames;
import dev.gameplat.forge.compat.ftbteams.FtbTeamsBridge;
import dev.gameplat.forge.network.ColorCardsNetwork;
import dev.gameplat.forge.network.DoudizhuNetwork;
import dev.gameplat.forge.network.HoldemNetwork;
import dev.gameplat.forge.network.RoomNetwork;
import dev.gameplat.forge.registry.FurnitureRegistry;
import dev.gameplat.forge.registry.SeatRegistry;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(GamePlat.MOD_ID)
public final class GamePlat {
    public static final String MOD_ID = "pekora_game_plat";

    public GamePlat(FMLJavaModLoadingContext context) {
        RoomNetwork.register();
        ColorCardsNetwork.register();
        DoudizhuNetwork.register();
        HoldemNetwork.register();
        FurnitureRegistry.register(context.getModEventBus());
        SeatRegistry.register(context.getModEventBus());
        if (ModList.get().isLoaded("ftbteams")) {
            FtbTeamsBridge.register();
        }
        LogUtils.getLogger().info("Pekora Game Plat initialized. Registered games: {}", BuiltInGames.REGISTRY.ids());
    }
}
