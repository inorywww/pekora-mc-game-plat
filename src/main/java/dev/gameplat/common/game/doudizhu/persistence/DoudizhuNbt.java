package dev.gameplat.common.game.doudizhu.persistence;

import dev.gameplat.common.game.ComputerNbt;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.game.doudizhu.session.SeatBindings;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;
import dev.gameplat.engine.games.colorcards.save.SnapshotException.Reason;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound.Bid;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound.Move;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.games.doudizhu.round.RoundSnapshot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

/** 桌心私有存档。包含暗底、秘密选择与历史绑定，不可直接用于客户端同步。 */
public final class DoudizhuNbt {
    private static final int VERSION = 1;
    private static final ComputerNbt COMPUTERS = new ComputerNbt(2, 3);
    private DoudizhuNbt() {}

    public static CompoundTag write(DoudizhuSession session) {
        var tag = new CompoundTag();
        var state = session.round().snapshot();
        var bindings = session.bindings();
        COMPUTERS.write(tag, session, VERSION);
        tag.putString("GameId", Doudizhu.GAME.id().value());
        tag.putUUID("TableId", session.tableId());
        tag.putUUID("RoundId", session.roundId());
        tag.putInt("OpeningSeat", state.openingSeat());
        tag.putLong("RedealSeed", state.redealSeed());
        tag.putInt("ForcedSeat", state.forcedSeat());
        tag.putInt("DealNumber", state.dealNumber());
        tag.putString("Phase", state.phase().name());
        tag.putLong("RemainingMs", state.remainingMillis());
        tag.put("Bottom", cards(state.bottom()));
        tag.put("Played", cards(state.played()));
        var seats = new ListTag();
        for (int id : bindings.chairs().keySet().stream().sorted().toList()) {
            var seat = new CompoundTag();
            seat.putInt("Seat", id);
            seat.putInt("Chair", bindings.chairs().get(id));
            seat.putBoolean("Vacant", session.isVacant(id));
            session.operator(id).ifPresent(player -> seat.putUUID("Operator", player));
            seat.put("Hand", cards(state.hands().get(id)));
            // -1 未选，0 不加倍，1 加倍。未选和不加倍在倒计时期间不能混淆。
            Boolean choice = state.choices().get(id);
            seat.putInt("Choice", choice == null ? -1 : choice ? 1 : 0);
            seats.add(seat);
        }
        tag.put("Seats", seats);
        var history = new ListTag();
        for (var player : bindings.history().keySet().stream().sorted().toList()) {
            var entry = new CompoundTag();
            entry.putUUID("Player", player);
            entry.putInt("Seat", bindings.history().get(player));
            if (bindings.names().containsKey(player)) entry.putString("Name", bindings.names().get(player));
            history.add(entry);
        }
        tag.put("SeatHistory", history);
        var bids = new ListTag();
        for (var bid : state.bids()) {
            var entry = new CompoundTag();
            entry.putInt("Seat", bid.seat());
            entry.putString("Action", bid.action().name());
            bids.add(entry);
        }
        tag.put("Bids", bids);
        state.turn().ifPresent(turn -> tag.put("Turn", writeTurn(turn)));
        return tag;
    }

    private static CompoundTag writeTurn(RoundSnapshot.Turn turn) {
        var tag = new CompoundTag();
        tag.putInt("Actor", turn.actor());
        tag.putInt("Leader", turn.leader());
        tag.putInt("Bombs", turn.bombs());
        tag.putBoolean("Rocket", turn.rocketPlayed());
        tag.put("Target", cards(turn.targetCards()));
        turn.lastMove().ifPresent(move -> tag.put("LastMove", writeMove(move)));
        var counts = new ListTag();
        for (int id : turn.playCounts().keySet().stream().sorted().toList()) {
            var entry = new CompoundTag();
            entry.putInt("Seat", id);
            entry.putInt("Count", turn.playCounts().get(id));
            if (turn.moves().containsKey(id)) entry.put("Move", writeMove(turn.moves().get(id)));
            counts.add(entry);
        }
        tag.put("PlayCounts", counts);
        return tag;
    }

    private static CompoundTag writeMove(Move move) {
        var tag = new CompoundTag();
        tag.putInt("Seat", move.seat());
        tag.put("Cards", cards(move.cards()));
        return tag;
    }

    private static ListTag cards(List<PokerCard> cards) {
        var tag = new ListTag();
        for (var card : cards) tag.add(StringTag.valueOf(card.id()));
        return tag;
    }

    public static DoudizhuSession read(UUID tableId, CompoundTag tag, Runnable onSettled, Runnable onDirty)
            throws SnapshotException {
        return read(tableId, tag, SeatSession.MILLIS, onSettled, onDirty);
    }

    public static DoudizhuSession read(UUID tableId, CompoundTag tag, LongSupplier clock,
                                       Runnable onSettled, Runnable onDirty) throws SnapshotException {
        try {
            if (!Doudizhu.GAME.id().value().equals(string(tag, "GameId"))) throw invalid("GameId");
            int version = integer(tag, "FormatVersion");
            if (version != VERSION && !COMPUTERS.mixed(version)) {
                throw new SnapshotException(Reason.UNSUPPORTED_VERSION, "Unsupported doudizhu format");
            }
            if (!uuid(tag, "TableId").equals(tableId)) throw invalid("TableId");
            var chairs = new HashMap<Integer, Integer>();
            var operators = new HashMap<Integer, UUID>();
            var hands = new HashMap<Integer, List<PokerCard>>();
            var choices = new HashMap<Integer, Boolean>();
            for (var seat : compounds(tag, "Seats")) {
                int id = integer(seat, "Seat");
                if (chairs.put(id, integer(seat, "Chair")) != null) throw invalid("duplicate seat");
                boolean vacant = bool(seat, "Vacant");
                if (vacant == seat.contains("Operator")) throw invalid("Operator");
                if (!vacant) operators.put(id, uuid(seat, "Operator"));
                hands.put(id, cards(seat, "Hand"));
                int choice = integer(seat, "Choice");
                if (choice < -1 || choice > 1) throw invalid("Choice");
                if (choice != -1) choices.put(id, choice == 1);
            }
            var history = new HashMap<UUID, Integer>();
            var names = new HashMap<UUID, String>();
            for (var entry : compounds(tag, "SeatHistory")) {
                var player = uuid(entry, "Player");
                if (history.put(player, integer(entry, "Seat")) != null) throw invalid("duplicate history");
                if (entry.contains("Name")) names.put(player, string(entry, "Name"));
            }
            var bindings = new SeatBindings(chairs, operators, history, names);
            var bids = new ArrayList<Bid>();
            for (var bid : compounds(tag, "Bids")) {
                bids.add(new Bid(integer(bid, "Seat"), Action.valueOf(string(bid, "Action"))));
            }
            var state = new RoundSnapshot(integer(tag, "OpeningSeat"), number(tag, "RedealSeed"),
                    integer(tag, "ForcedSeat"), integer(tag, "DealNumber"), Phase.valueOf(string(tag, "Phase")),
                    number(tag, "RemainingMs"), bids, choices, hands, cards(tag, "Bottom"), cards(tag, "Played"),
                    tag.contains("Turn") ? Optional.of(readTurn(compound(tag, "Turn"))) : Optional.empty());
            var computers = COMPUTERS.read(tag, version, chairs.size(), operators);
            return DoudizhuSession.restore(tableId, uuid(tag, "RoundId"), bindings, state, computers, clock,
                    onSettled, onDirty);
        } catch (RuntimeException ex) {
            // 格式和规则约束的错误统一交给桌子保留原始 NBT，禁止部分恢复。
            throw new SnapshotException(Reason.CORRUPTED, "Invalid doudizhu snapshot: " + ex.getMessage());
        }
    }

    private static RoundSnapshot.Turn readTurn(CompoundTag tag) {
        var counts = new HashMap<Integer, Integer>();
        var moves = new HashMap<Integer, Move>();
        for (var row : compounds(tag, "PlayCounts")) {
            int id = integer(row, "Seat");
            if (counts.put(id, integer(row, "Count")) != null) throw invalid("duplicate play count");
            if (row.contains("Move")) moves.put(id, move(compound(row, "Move")));
        }
        return new RoundSnapshot.Turn(integer(tag, "Actor"), integer(tag, "Leader"), integer(tag, "Bombs"),
                bool(tag, "Rocket"), counts, cards(tag, "Target"), moves,
                tag.contains("LastMove") ? Optional.of(move(compound(tag, "LastMove"))) : Optional.empty());
    }

    private static Move move(CompoundTag tag) {
        return new Move(integer(tag, "Seat"), cards(tag, "Cards"));
    }

    // NBT 默认 getter 在字段缺失或类型错误时会返回 0 或空集合，可能把坏档误判为有效的零号席位。
    private static List<PokerCard> cards(CompoundTag tag, String key) {
        var list = list(tag, key, Tag.TAG_STRING);
        if (list.size() > PokerCard.deck().size()) throw invalid(key);
        return list.stream().map(item -> PokerCard.fromId(item.getAsString())).toList();
    }

    private static List<CompoundTag> compounds(CompoundTag tag, String key) {
        return list(tag, key, Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast).toList();
    }

    private static ListTag list(CompoundTag tag, String key, int type) {
        if (!(tag.get(key) instanceof ListTag list) || !list.isEmpty() && list.getElementType() != type) {
            throw invalid(key);
        }
        return list;
    }

    private static CompoundTag compound(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_COMPOUND)) throw invalid(key);
        return tag.getCompound(key);
    }

    private static int integer(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_INT)) throw invalid(key);
        return tag.getInt(key);
    }

    private static long number(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_LONG)) throw invalid(key);
        return tag.getLong(key);
    }

    private static String string(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_STRING)) throw invalid(key);
        return tag.getString(key);
    }

    private static boolean bool(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_BYTE) || tag.getByte(key) < 0 || tag.getByte(key) > 1) throw invalid(key);
        return tag.getBoolean(key);
    }

    private static UUID uuid(CompoundTag tag, String key) {
        if (!tag.hasUUID(key)) throw invalid(key);
        return tag.getUUID(key);
    }

    private static IllegalArgumentException invalid(String key) {
        return new IllegalArgumentException("Invalid or missing " + key);
    }
}
