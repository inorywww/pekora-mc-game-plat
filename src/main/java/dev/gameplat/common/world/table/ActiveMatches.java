package dev.gameplat.common.world.table;

import dev.gameplat.common.game.SeatSession;
import dev.gameplat.engine.Presence;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 追踪已加载且有对局的桌子。终局仍需展示桌面，只有活跃对局接收在线状态变化。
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

    public static Set<TableBlockEntity> loadedTables() {
        return Set.copyOf(TABLES);
    }

    public static void onPlayerLogin(UUID playerId) {
        updateConnection(playerId, true);
    }

    public static void onPlayerLogout(UUID playerId) {
        updateConnection(playerId, false);
    }

    private static void updateConnection(UUID playerId, boolean online) {
        for (TableBlockEntity table : loadedTables()) {
            if (table.isRemoved() || table.latestSession(SeatSession.class).isEmpty()) {
                TABLES.remove(table);
                continue;
            }
            table.activeSeats().ifPresent(session -> {
                if (online) {
                    session.markOnline(playerId);
                } else if (session.seatOf(playerId).isPresent()) {
                    session.updatePresence(playerId, Presence.OFFLINE);
                }
            });
        }
    }
}
