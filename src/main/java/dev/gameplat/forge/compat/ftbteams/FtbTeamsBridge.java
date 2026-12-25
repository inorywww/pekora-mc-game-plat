package dev.gameplat.forge.compat.ftbteams;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.compat.TeamAccess;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * FTB Teams 可选服务端桥接（遵循 docs/compatibility/README.md C2）。
 * 仅在确认安装 ftbteams 后加载；通过反射调用公开 API，未安装或 API 变化时安全回退为非同队。
 */
public final class FtbTeamsBridge {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final Method api;
    private final Method isManagerLoaded;
    private final Method getManager;
    private final Method getServer;
    private final Method sameTeam;
    private boolean warned;

    // Forge 并行构造模组，此时 FTB Teams 可能还没有给 api() 安装实例。
    // 只从公开接口解析方法，不保留任何世界的管理器或队伍关系。
    FtbTeamsBridge(Class<?> entry) throws NoSuchMethodException {
        api = entry.getMethod("api");
        Class<?> apiType = api.getReturnType();
        isManagerLoaded = apiType.getMethod("isManagerLoaded");
        getManager = apiType.getMethod("getManager");
        Class<?> managerType = getManager.getReturnType();
        getServer = managerType.getMethod("getServer");
        sameTeam = managerType.getMethod("arePlayersInSameTeam", UUID.class, UUID.class);
    }

    public static void register() {
        try {
            var entry = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI", false,
                    FtbTeamsBridge.class.getClassLoader());
            var bridge = new FtbTeamsBridge(entry);
            TeamAccess.install(bridge::areTeammates);
            LOGGER.info("Registered FTB Teams permission checks for Pekora Game Plat.");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            TeamAccess.reset();
            LOGGER.warn("Unable to bind FTB Teams API. Team permissions are unavailable.", ex);
        }
    }

    boolean areTeammates(Object server, UUID first, UUID second) {
        if (server == null) return false;
        try {
            Object current = api.invoke(null);
            if (current == null || !Boolean.TRUE.equals(isManagerLoaded.invoke(current))) return false;
            Object manager = getManager.invoke(current);
            // 集成服可在同一 JVM 重开世界，旧管理器不能给新世界授权。
            if (manager == null || getServer.invoke(manager) != server) return false;
            boolean result = Boolean.TRUE.equals(sameTeam.invoke(manager, first, second));
            if (warned) {
                warned = false;
                LOGGER.info("FTB Teams permission checks recovered.");
            }
            return result;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            if (!warned) {
                warned = true;
                LOGGER.warn("FTB Teams lookup failed. Denying team access until the next successful lookup.", ex);
            }
            return false;
        }
    }
}
