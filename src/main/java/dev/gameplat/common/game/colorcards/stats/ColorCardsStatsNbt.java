package dev.gameplat.common.game.colorcards.stats;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.stats.ColorCardsStats;
import dev.gameplat.engine.games.colorcards.view.Settlement.Outcome;
import dev.gameplat.engine.stats.MatchLedger;
import dev.gameplat.engine.stats.MatchRecord;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class ColorCardsStatsNbt {
    private static final int VERSION = 1;

    private ColorCardsStatsNbt() {}

    static CompoundTag write(MatchLedger<Outcome, ColorCardsStats> ledger) {
        var root = new CompoundTag();
        root.putInt("Version", VERSION);
        root.putString("Game", ColorCards.GAME.id().value());
        var players = new CompoundTag();
        var names = ledger.names();
        ledger.totals().forEach((id, stats) -> {
            var row = new CompoundTag();
            row.putLong("Wins", stats.wins());
            row.putLong("Losses", stats.losses());
            row.putLong("Draws", stats.draws());
            if (names.containsKey(id)) row.putString("Name", names.get(id));
            players.put(id.toString(), row);
        });
        root.put("Players", players);
        var rounds = new CompoundTag();
        ledger.recorded().forEach((id, results) -> {
            var row = new CompoundTag();
            results.forEach((player, result) -> row.putString(player.toString(), result.name()));
            rounds.put(id.toString(), row);
        });
        root.put("Rounds", rounds);
        return root;
    }

    static MatchLedger<Outcome, ColorCardsStats> read(CompoundTag root) {
        if (!root.contains("Version", Tag.TAG_INT) || root.getInt("Version") != VERSION
                || !ColorCards.GAME.id().value().equals(root.getString("Game"))) {
            throw new IllegalArgumentException("Unsupported stats format or game");
        }
        var players = compound(root, "Players");
        var names = new HashMap<UUID, String>();
        var totals = new HashMap<UUID, ColorCardsStats>();
        for (String key : players.getAllKeys()) {
            UUID player = id(key);
            var row = compound(players, key);
            if (row.contains("Name")) {
                String name = row.getString("Name");
                if (name.isBlank()) throw new IllegalArgumentException("Invalid player name");
                names.put(player, name);
            }
            totals.put(player, new ColorCardsStats(count(row, "Wins"), count(row, "Losses"), count(row, "Draws")));
        }

        // 用每局结果重建去重表并核对累计值，全部通过后才交给世界使用。
        var ledger = ColorCardsStats.newLedger();
        var rounds = compound(root, "Rounds");
        for (String key : rounds.getAllKeys()) {
            var row = compound(rounds, key);
            if (row.size() > ColorCards.GAME.maxPlayers()) throw new IllegalArgumentException("Too many players");
            Map<UUID, Outcome> results = new HashMap<>();
            for (String player : row.getAllKeys()) {
                results.put(id(player), Outcome.valueOf(row.getString(player)));
            }
            ledger.submit(new MatchRecord<>(ColorCards.GAME.id(), id(key), results), names);
        }
        if (!ledger.totals().equals(totals)) throw new IllegalArgumentException("Inconsistent stats totals");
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

    private static long count(CompoundTag row, String key) {
        if (!row.contains(key, Tag.TAG_LONG)) throw new IllegalArgumentException("Invalid " + key);
        return row.getLong(key);
    }
}
