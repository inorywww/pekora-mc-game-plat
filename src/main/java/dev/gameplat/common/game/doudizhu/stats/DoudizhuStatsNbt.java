package dev.gameplat.common.game.doudizhu.stats;

import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.stats.DoudizhuStats;
import dev.gameplat.engine.stats.MatchLedger;
import dev.gameplat.engine.stats.MatchRecord;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.HashMap;
import java.util.UUID;

final class DoudizhuStatsNbt {
    private static final int VERSION = 1;

    private DoudizhuStatsNbt() {}

    static CompoundTag write(MatchLedger<Integer, DoudizhuStats> ledger) {
        var root = new CompoundTag();
        root.putInt("Version", VERSION);
        root.putString("Game", Doudizhu.GAME.id().value());
        var players = new CompoundTag();
        var names = ledger.names();
        ledger.totals().forEach((id, stats) -> {
            var row = new CompoundTag();
            row.putLong("Games", stats.games());
            row.putLong("Wins", stats.wins());
            row.putLong("Points", stats.points());
            if (names.containsKey(id)) row.putString("Name", names.get(id));
            players.put(id.toString(), row);
        });
        root.put("Players", players);
        var rounds = new CompoundTag();
        ledger.recorded().forEach((id, results) -> {
            var row = new CompoundTag();
            results.forEach((player, change) -> row.putInt(player.toString(), change));
            rounds.put(id.toString(), row);
        });
        root.put("Rounds", rounds);
        return root;
    }

    static MatchLedger<Integer, DoudizhuStats> read(CompoundTag root) {
        if (!root.contains("Version", Tag.TAG_INT) || root.getInt("Version") != VERSION
                || !Doudizhu.GAME.id().value().equals(root.getString("Game"))) {
            throw new IllegalArgumentException("Unsupported doudizhu stats format or game");
        }
        var players = compound(root, "Players");
        var names = new HashMap<UUID, String>();
        var totals = new HashMap<UUID, DoudizhuStats>();
        for (String key : players.getAllKeys()) {
            UUID player = id(key);
            var row = compound(players, key);
            if (row.contains("Name")) {
                String name = row.getString("Name");
                if (name.isBlank() || name.length() > 64) throw new IllegalArgumentException("Invalid player name");
                names.put(player, name);
            }
            totals.put(player, new DoudizhuStats(number(row, "Games"), number(row, "Wins"), number(row, "Points")));
        }

        var ledger = DoudizhuStats.newLedger();
        var rounds = compound(root, "Rounds");
        for (String key : rounds.getAllKeys()) {
            var row = compound(rounds, key);
            if (row.isEmpty() || row.size() > Doudizhu.GAME.maxPlayers()) {
                throw new IllegalArgumentException("Invalid player count");
            }
            var results = new HashMap<UUID, Integer>();
            for (String player : row.getAllKeys()) {
                if (!row.contains(player, Tag.TAG_INT)) throw new IllegalArgumentException("Invalid point change");
                results.put(id(player), row.getInt(player));
            }
            // 空席不入账，只有三席均有操作者时才要求账面净变化为零。
            if (Doudizhu.GAME.supportsPlayerCount(row.size())
                    && results.values().stream().mapToLong(Integer::longValue).sum() != 0) {
                throw new IllegalArgumentException("Unbalanced doudizhu result");
            }
            ledger.submit(new MatchRecord<>(Doudizhu.GAME.id(), id(key), results), names);
        }
        if (!ledger.totals().equals(totals)) throw new IllegalArgumentException("Inconsistent doudizhu totals");
        return ledger;
    }

    private static UUID id(String key) {
        UUID id = UUID.fromString(key);
        if (!id.toString().equals(key)) throw new IllegalArgumentException("Noncanonical UUID");
        return id;
    }

    private static CompoundTag compound(CompoundTag parent, String key) {
        if (!parent.contains(key, Tag.TAG_COMPOUND)) throw new IllegalArgumentException("Invalid " + key);
        return parent.getCompound(key);
    }

    private static long number(CompoundTag row, String key) {
        if (!row.contains(key, Tag.TAG_LONG)) throw new IllegalArgumentException("Invalid " + key);
        return row.getLong(key);
    }
}
