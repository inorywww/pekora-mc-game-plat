package dev.gameplat.common.game;

import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;
import dev.gameplat.engine.games.colorcards.save.SnapshotException.Reason;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 各款游戏分配自己的混合局格式号，旧版不能把未识别的陪玩席还原成真人。 */
public record ComputerNbt(int computerVersion, int maidVersion) {
    private static final String KEY = "Computers";
    private static final String COUNT = "ComputerCount";
    private static final String MAID_COUNT = "MaidCount";

    public boolean mixed(int version) {
        return version == computerVersion || version == maidVersion;
    }

    public void write(CompoundTag tag, SeatSession session, int humanVersion) {
        var roster = session.computers();
        int mixedVersion = roster.maids().isEmpty() ? computerVersion : maidVersion;
        tag.putInt("FormatVersion", roster.ranked() ? humanVersion : mixedVersion);
        if (roster.ranked()) return;
        var entries = new ListTag();
        for (int seat : roster.controlledSeats().stream().sorted().toList()) {
            var row = new CompoundTag();
            row.putInt("Seat", seat);
            row.putUUID("Participant", session.controls().current(seat).orElseThrow().participant());
            var maid = roster.maids().get(seat);
            if (maid != null) row.putUUID("Maid", maid);
            else row.putString("Appearance", roster.bySeat().get(seat).name());
            entries.add(row);
        }
        // 单独核对数量，丢行或丢失实体类型不能使陪玩席变成离线真人。
        tag.putInt(COUNT, entries.size());
        if (!roster.maids().isEmpty()) tag.putInt(MAID_COUNT, roster.maids().size());
        tag.put(KEY, entries);
    }

    public ComputerRoster read(CompoundTag tag, int version, int seatCount, Map<Integer, UUID> operators)
            throws SnapshotException {
        if (!mixed(version)) {
            if (tag.contains(KEY) || tag.contains(COUNT) || tag.contains(MAID_COUNT)) throw invalid();
            return ComputerRoster.EMPTY;
        }
        if (!(tag.get(KEY) instanceof ListTag rows) || rows.getElementType() != Tag.TAG_COMPOUND
                || !tag.contains(COUNT, Tag.TAG_INT) || tag.getInt(COUNT) != rows.size()
                || rows.isEmpty() || rows.size() >= seatCount) throw invalid();
        boolean withMaids = version == maidVersion;
        if (withMaids != tag.contains(MAID_COUNT)
                || withMaids && (!tag.contains(MAID_COUNT, Tag.TAG_INT) || tag.getInt(MAID_COUNT) <= 0)) throw invalid();

        var computers = new HashMap<Integer, ComputerAppearance>();
        var maids = new HashMap<Integer, UUID>();
        try {
            for (var entry : rows) {
                var row = (CompoundTag) entry;
                int seat = row.getInt("Seat");
                if (!row.contains("Seat", Tag.TAG_INT) || !row.hasUUID("Participant")
                        || !row.getUUID("Participant").equals(operators.get(seat))
                        || computers.containsKey(seat) || maids.containsKey(seat)) throw invalid();
                if (row.contains("Maid")) {
                    if (!withMaids || !row.hasUUID("Maid") || row.contains("Appearance")
                            || !row.getUUID("Maid").equals(operators.get(seat))) throw invalid();
                    maids.put(seat, row.getUUID("Maid"));
                } else {
                    if (!row.contains("Appearance", Tag.TAG_STRING)) throw invalid();
                    computers.put(seat, ComputerAppearance.valueOf(row.getString("Appearance")));
                }
            }
            if (maids.size() != tag.getInt(MAID_COUNT)) throw invalid();
            return new ComputerRoster(computers, maids);
        } catch (IllegalArgumentException ex) {
            throw invalid();
        }
    }

    private static SnapshotException invalid() {
        return new SnapshotException(Reason.CORRUPTED, "Invalid computer or maid roster");
    }
}
