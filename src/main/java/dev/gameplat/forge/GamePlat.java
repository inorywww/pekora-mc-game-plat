package dev.gameplat.forge;

import com.mojang.logging.LogUtils;
import dev.gameplat.engine.GameId;
import dev.gameplat.forge.registry.FurnitureRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(GamePlat.MOD_ID)
public final class GamePlat {
    public static final String MOD_ID = "pekora_game_plat";

    public GamePlat(FMLJavaModLoadingContext context) {
        FurnitureRegistry.register(context.getModEventBus());
        LogUtils.getLogger().info("Pekora Game Plat initialized. Engine namespace: {}", GameId.class.getPackageName());
    }
}
