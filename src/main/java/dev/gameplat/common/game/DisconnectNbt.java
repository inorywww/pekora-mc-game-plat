package dev.gameplat.common.game;

import dev.gameplat.common.game.DisconnectTracker.State;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;
import dev.gameplat.engine.games.colorcards.save.SnapshotException.Reason;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.HashMap;

/** 仅保留真人的断线进度和接管状态。策略、操作请求和墙上时间都不跨存档。 */
public final class DisconnectNbt {
    private static final String KEY = "Disconnects";

    private DisconnectNbt() {}

    public static void write(CompoundTag tag, SeatSession session) {
        if (session.controls().closed()) return;
        var rows = new ListTag();
        var snapshot = session.disconnects().snapshot();
        for (int seat : snapshot.keySet().stream().sorted().toList()) {
            var state = snapshot.get(seat);
            if (state.elapsed() == 0) continue;
            var row = new CompoundTag();
            row.putInt("Seat", seat);
            row.putUUID("Player", state.player());
            row.putInt("ElapsedMillis", state.elapsed());
            row.putBoolean("Managed", state.managed());
            rows.add(row);
        }
        if (!rows.isEmpty()) tag.put(KEY, rows);
    }

    public static void restore(CompoundTag tag, SeatSession session) throws SnapshotException {
        if (!tag.contains(KEY)) return;
        if (!(tag.get(KEY) instanceof ListTag rows) || rows.getElementType() != Tag.TAG_COMPOUND
                || rows.isEmpty() || rows.size() > session.seatIds().size()) throw invalid();
        var saved = new HashMap<Integer, State>();
        for (var entry : rows) {
            var row = (CompoundTag) entry;
            int seat = row.getInt("Seat");
            int elapsed = row.getInt("ElapsedMillis");
            int managed = row.getByte("Managed");
            if (!row.contains("Seat", Tag.TAG_INT) || !row.hasUUID("Player")
                    || !row.contains("ElapsedMillis", Tag.TAG_INT) || !row.contains("Managed", Tag.TAG_BYTE)
                    || elapsed <= 0 || elapsed > DisconnectTracker.DELAY_MILLIS || managed < 0 || managed > 1
                    || managed == 1 && elapsed != DisconnectTracker.DELAY_MILLIS || saved.containsKey(seat)
                    || session.computers().isComputer(seat)
                    || session.seatOf(row.getUUID("Player")).orElse(-1) != seat) throw invalid();
            saved.put(seat, new State(row.getUUID("Player"), elapsed, managed == 1));
        }
        for (var entry : saved.entrySet()) {
            if (!session.disconnects().restore(session, entry.getKey(), entry.getValue())) throw invalid();
        }
    }

    private static SnapshotException invalid() {
        return new SnapshotException(Reason.CORRUPTED, "Invalid disconnected player binding or timer");
    }
}
