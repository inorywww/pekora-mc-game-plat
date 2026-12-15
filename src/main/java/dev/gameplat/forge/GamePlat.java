package dev.gameplat.forge;

import com.mojang.logging.LogUtils;
import dev.gameplat.engine.GameId;
import net.minecraftforge.fml.common.Mod;

@Mod(GamePlat.MOD_ID)
public final class GamePlat {
    public static final String MOD_ID = "pekora_game_plat";

    public GamePlat() {
        LogUtils.getLogger().info("Pekora Game Plat initialized. Engine namespace: {}", GameId.class.getPackageName());
    }
}
