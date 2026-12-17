package dev.gameplat.forge.compat.ftbteams;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.compat.TeamAccess;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.UUID;

/**
 * FTB Teams 可选服务端桥接（遵循 COMPATIBILITY.md C2）。
 * 仅在确认安装 ftbteams 后加载；通过反射调用公开 API，未安装或 API 变化时安全回退为非同队。
 */
public final class FtbTeamsBridge {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean loggedError;

    private FtbTeamsBridge() {}

    public static void register() {
        try {
            Class<?> apiClass = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
            Method apiMethod = apiClass.getMethod("api");
            Object api = apiMethod.invoke(null);
            Method isLoadedMethod = api.getClass().getMethod("isManagerLoaded");
            Method getManagerMethod = api.getClass().getMethod("getManager");

            TeamAccess.install((server, first, second) ->
                    querySameTeam(api, isLoadedMethod, getManagerMethod, server, first, second));
            LOGGER.info("FTB Teams integration enabled for Pekora Game Plat.");
        } catch (Throwable ex) {
            LOGGER.warn("FTB Teams detected but API bridge could not initialize; falling back to no-team policy: {}",
                    ex.toString());
        }
    }

    private static boolean querySameTeam(Object api, Method isLoadedMethod, Method getManagerMethod,
                                         @Nullable MinecraftServer server, UUID first, UUID second) {
        try {
            if (!(boolean) isLoadedMethod.invoke(api)) return false;
            Object manager = getManagerMethod.invoke(api);
            if (manager == null) return false;
            Method sameTeam = manager.getClass().getMethod("arePlayersInSameTeam", UUID.class, UUID.class);
            return Boolean.TRUE.equals(sameTeam.invoke(manager, first, second));
        } catch (Throwable ex) {
            if (!loggedError) {
                loggedError = true;
                LOGGER.warn("FTB Teams same-team check failed; falling back to false: {}", ex.toString());
            }
            return false;
        }
    }
}
