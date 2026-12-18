package dev.gameplat.common.world.table;

import dev.gameplat.engine.games.colorcards.Presence;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 追踪已加载且存在活跃对局的桌子，用于在玩家已暂离后下线时同步标记 OFFLINE。
 * 仅持有弱引用，区块卸载或清空时主动移除，不扫描世界。
 */
public final class ActiveMatches {
    private static final Set<TableBlockEntity> TABLES = Collections.newSetFromMap(new WeakHashMap<>());

    private ActiveMatches() {}

    static void register(TableBlockEntity table) {
        TABLES.add(table);
    }

    static void unregister(TableBlockEntity table) {
        TABLES.remove(table);
    }

    public static void onPlayerLogin(UUID playerId) {
        updateConnection(playerId, true);
    }

    public static void onPlayerLogout(UUID playerId) {
        updateConnection(playerId, false);
    }

    private static void updateConnection(UUID playerId, boolean online) {
        for (TableBlockEntity table : Set.copyOf(TABLES)) {
            if (table.isRemoved() || !table.hasActiveMatch()) {
                TABLES.remove(table);
                continue;
            }
            table.activeSession().ifPresent(session -> {
                if (online) {
                    session.markOnline(playerId);
                } else if (session.seatOf(playerId).isPresent()) {
                    session.updatePresence(playerId, Presence.OFFLINE);
                }
            });
        }
    }
}
