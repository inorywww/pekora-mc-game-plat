package dev.gameplat.common.game.texasholdem.stats;

import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.texasholdem.stats.HoldemStats;
import dev.gameplat.engine.stats.MatchLedger;
import dev.gameplat.engine.stats.MatchRecord;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.HashMap;
import java.util.UUID;

/** 长期战绩只需要每场净变化与玩家累计值，不能借用含完整牌序的桌心快照。 */
final class HoldemStatsNbt {
    private static final int VERSION = 1;

    private HoldemStatsNbt() {}

    static CompoundTag write(MatchLedger<Integer, HoldemStats> ledger) {
        var root = new CompoundTag();
        root.putInt("Version", VERSION);
        root.putString("Game", TexasHoldem.GAME.id().value());
        var players = new CompoundTag();
        var names = ledger.names();
        ledger.totals().forEach((id, stats) -> {
            var row = new CompoundTag();
            row.putLong("Games", stats.games());
            row.putLong("Net", stats.net());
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

    static MatchLedger<Integer, HoldemStats> read(CompoundTag root) {
        if (!root.contains("Version", Tag.TAG_INT) || root.getInt("Version") != VERSION
                || !TexasHoldem.GAME.id().value().equals(root.getString("Game"))) {
            throw new IllegalArgumentException("Unsupported Holdem stats format or game");
        }
        var players = compound(root, "Players");
        var names = new HashMap<UUID, String>();
        var totals = new HashMap<UUID, HoldemStats>();
        for (String key : players.getAllKeys()) {
            UUID player = id(key);
            var row = compound(players, key);
            if (row.contains("Name")) {
                String name = row.getString("Name");
                if (name.isBlank() || name.length() > 64) throw new IllegalArgumentException("Invalid player name");
                names.put(player, name);
            }
            if (!row.contains("Games", Tag.TAG_LONG) || !row.contains("Net", Tag.TAG_LONG)) {
                throw new IllegalArgumentException("Invalid Holdem totals");
            }
            totals.put(player, new HoldemStats(row.getLong("Games"), row.getLong("Net")));
        }

        var ledger = HoldemStats.newLedger();
        var rounds = compound(root, "Rounds");
        for (String key : rounds.getAllKeys()) {
            var row = compound(rounds, key);
            var results = new HashMap<UUID, Integer>();
            for (String player : row.getAllKeys()) {
                if (!row.contains(player, Tag.TAG_INT)) throw new IllegalArgumentException("Invalid net change");
                results.put(id(player), row.getInt(player));
            }
            var record = new MatchRecord<>(TexasHoldem.GAME.id(), id(key), results);
            HoldemStats.validate(record);
            ledger.submit(record, names);
        }
        if (!ledger.totals().equals(totals)) throw new IllegalArgumentException("Inconsistent Holdem totals");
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
}
