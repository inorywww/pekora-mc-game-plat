package dev.gameplat.common.compat;

import net.minecraft.server.MinecraftServer;

import javax.annotation.Nullable;
import java.util.Objects;
import java.util.UUID;

/**
 * 服务端同队判定抽象入口。
 * 默认无队伍实现绝不将两个未知/未组队玩家视为同队；检测到 FTB Teams 时由可选桥接类注入。
 */
public final class TeamAccess {
    @FunctionalInterface
    public interface Provider {
        boolean areTeammates(@Nullable MinecraftServer server, UUID first, UUID second);
    }

    private static final Provider NO_TEAM = (server, first, second) -> false;
    private static volatile Provider provider = NO_TEAM;

    private TeamAccess() {}

    public static void install(Provider next) {
        provider = Objects.requireNonNull(next, "provider");
    }

    public static void reset() {
        provider = NO_TEAM;
    }

    public static boolean areTeammates(@Nullable MinecraftServer server, @Nullable UUID first, @Nullable UUID second) {
        if (first == null || second == null) return false;
        if (first.equals(second)) return true;
        try {
            return provider.areTeammates(server, first, second);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
