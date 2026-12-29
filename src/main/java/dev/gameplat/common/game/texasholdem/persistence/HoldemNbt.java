package dev.gameplat.common.game.texasholdem.persistence;

import dev.gameplat.common.game.ComputerNbt;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.engine.SnapshotException.Reason;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Phase;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.ResultFormat;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Round;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Stake;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.UUID;
import java.util.function.LongSupplier;

/** 桌心私有存档。整副牌仅在此读写，客户端同步不复用存档格式。 */
public final class HoldemNbt {
    private static final int HUMAN_VERSION = 1;
    private static final ComputerNbt COMPUTERS = new ComputerNbt(2, 3);

    private HoldemNbt() {}

    public static CompoundTag write(HoldemSession session) {
        var tag = new CompoundTag();
        var state = session.match().snapshot();
        tag.putString("GameId", TexasHoldem.GAME.id().value());
        COMPUTERS.write(tag, session, HUMAN_VERSION);
        tag.putUUID("TableId", session.tableId());
        tag.putUUID("RoundId", session.roundId());
        tag.putInt("Hand", state.hand());
        tag.putInt("FirstDealer", state.firstDealer());
        tag.putString("Phase", state.phase().name());
        tag.putLong("RemainingMs", state.remainingMillis());
        tag.putBoolean("ResultNotified", session.resultNotified());
        tag.putInt("BoardSize", state.boardSize());
        if (state.phase() == Phase.RESULT) {
            tag.putInt("FoldRefundMs", HandResult.REFUND_ARRIVAL_MILLIS);
            tag.putIntArray("ReadySeats", session.readySeats().stream().mapToInt(Integer::intValue).sorted().toArray());
        }
        if (state.phase() == Phase.DEAL || state.phase() == Phase.SHOWDOWN) {
            var motion = session.motion();
            // 旧档没有当时的收池与翻牌过程，再次保存时也不虚构进度。
            if (motion.dealing() || motion.fromBoard() < state.boardSize() || motion.runout() || !motion.collecting().isEmpty()) {
                var progress = presentation(motion, session.time().elapsed());
                if (singleRunoutCard(state)) progress.putInt("RunoutCardMs", HoldemMotion.RUNOUT_CARD_MILLIS);
                tag.put("Presentation", progress);
            }
        }
        if (!session.motion().actions().isEmpty()) {
            var recent = new ListTag();
            for (var action : session.motion().actions()) {
                // 只让尚在阻塞展示的阶段按原进度续播。普通操作只恢复文字。
                var e = tag.contains("Presentation") ? action : action.earlier(120_000);
                var row = new CompoundTag();
                row.putLong("Id", e.id());
                row.putInt("At", e.at());
                row.putInt("Seat", e.seat());
                row.putString("Kind", e.kind().name());
                row.putInt("Amount", e.amount());
                row.putInt("Paid", e.paid());
                row.putString("Source", e.source().name());
                recent.add(row);
            }
            tag.put("RecentActions", recent);
        }
        var deck = new ListTag();
        for (var card : state.deck()) deck.add(StringTag.valueOf(card.id()));
        tag.put("Deck", deck);

        var round = state.round();
        tag.putInt("BettingBoardSize", round.boardSize());
        tag.putInt("After", round.after());
        tag.putInt("Actor", round.actor());
        tag.putInt("Increment", round.increment());
        var seats = new ListTag();
        for (var member : session.members()) {
            var row = new CompoundTag();
            row.putInt("Seat", member.seatId());
            row.putInt("Chair", member.chairIndex());
            row.putUUID("Player", member.playerId());
            var name = session.names().get(member.playerId());
            if (name != null) row.putString("Name", name);
            var stake = round.stakes().get(member.seatId());
            row.putInt("Opening", stake.opening());
            row.putInt("Invested", stake.invested());
            row.putInt("Paid", stake.paid());
            row.putBoolean("Folded", stake.folded());
            row.putBoolean("Acted", stake.acted());
            seats.add(row);
        }
        tag.put("Seats", seats);
        return tag;
    }

    public static HoldemSession read(UUID tableId, CompoundTag tag, Runnable settled, Runnable dirty)
            throws SnapshotException {
        return read(tableId, tag, SeatSession.MILLIS, settled, dirty);
    }

    public static HoldemSession read(UUID tableId, CompoundTag tag, LongSupplier clock, Runnable settled, Runnable dirty)
            throws SnapshotException {
        if (!TexasHoldem.GAME.id().value().equals(tag.getString("GameId"))) throw invalid("GameId");
        int version = integer(tag, "FormatVersion");
        if (version != HUMAN_VERSION && !COMPUTERS.mixed(version)) {
            throw new SnapshotException(Reason.UNSUPPORTED_VERSION, "Unsupported Texas Hold'em snapshot");
        }
        if (!tableId.equals(uuid(tag, "TableId"))) throw invalid("TableId");
        var cards = tag.getList("Deck", Tag.TAG_STRING);
        var seats = tag.getList("Seats", Tag.TAG_COMPOUND);
        if (cards.size() != 52 || seats.size() < 2 || seats.size() > 8) throw invalid("Deck or Seats");
        if (!tag.contains("RemainingMs", Tag.TAG_LONG)) throw invalid("RemainingMs");
        try {
            var members = new ArrayList<Member>();
            var names = new HashMap<UUID, String>();
            var participants = new HashMap<Integer, UUID>();
            var stakes = new HashMap<Integer, Stake>();
            for (var entry : seats) {
                var row = (CompoundTag) entry;
                int id = integer(row, "Seat");
                UUID player = uuid(row, "Player");
                members.add(new Member(player, integer(row, "Chair"), id));
                participants.put(id, player);
                if (row.contains("Name")) {
                    if (!row.contains("Name", Tag.TAG_STRING)) throw invalid("Name");
                    names.put(player, row.getString("Name"));
                }
                var stake = new Stake(integer(row, "Opening"), integer(row, "Invested"), integer(row, "Paid"),
                        bool(row, "Folded"), bool(row, "Acted"));
                if (stakes.put(id, stake) != null) throw invalid("Duplicate seat");
            }
            var round = new Round(integer(tag, "BettingBoardSize"), integer(tag, "After"),
                    integer(tag, "Actor"), integer(tag, "Increment"), stakes);
            var deck = cards.stream().map(c -> HoldemCard.fromId(c.getAsString())).toList();
            var state = new HoldemSnapshot(integer(tag, "Hand"), integer(tag, "FirstDealer"), deck, round,
                    integer(tag, "BoardSize"), Phase.valueOf(tag.getString("Phase")), tag.getLong("RemainingMs"));
            var roster = COMPUTERS.read(tag, version, members.size(), participants);
            var id = uuid(tag, "RoundId");
            boolean notified = bool(tag, "ResultNotified");
            boolean legacy = !tag.contains("ReadySeats");
            if (!legacy && (!tag.contains("ReadySeats", Tag.TAG_INT_ARRAY) || state.phase() != Phase.RESULT)) {
                throw invalid("ReadySeats");
            }
            var recent = new ArrayList<HoldemAction>();
            if (tag.contains("RecentActions")) {
                if (!(tag.get("RecentActions") instanceof ListTag list) || list.size() > 4) throw invalid("RecentActions");
                for (int i = 0; i < list.size(); i++) {
                    var row = list.getCompound(i);
                    // 一把最多投入 8000 枚，另有四轮过牌、弃牌和系统行。拒绝损坏的计数，避免续写溢出。
                    if (row.getLong("Id") > 8192) throw invalid("RecentActions");
                    var event = new HoldemAction(row.getLong("Id"), integer(row, "At"), integer(row, "Seat"),
                            HoldemAction.Kind.valueOf(row.getString("Kind")), integer(row, "Amount"),
                            integer(row, "Paid"), HoldemAction.Source.valueOf(row.getString("Source")));
                    if (event.seat() >= 0 && !stakes.containsKey(event.seat())) throw invalid("RecentActions");
                    recent.add(tag.contains("Presentation") ? event : event.earlier(120_000));
                }
            }
            HoldemSession session;
            if (state.phase() == Phase.RESULT) {
                if (tag.contains("Presentation")) throw invalid("Presentation");
                var format = legacy ? ResultFormat.LEGACY : ResultFormat.SEPARATE_REFUND;
                if (!legacy && tag.contains("FoldRefundMs")) {
                    if (integer(tag, "FoldRefundMs") != HandResult.REFUND_ARRIVAL_MILLIS) throw invalid("FoldRefundMs");
                    format = ResultFormat.CURRENT;
                }
                session = HoldemSession.restoreResult(tableId, id, members, names, roster, state, notified, clock,
                        settled, dirty, tag.getIntArray("ReadySeats"), format);
            } else if (tag.contains("Presentation")) {
                var progress = tag.getCompound("Presentation");
                int elapsed = integer(progress, "ElapsedMs");
                if (singleRunoutCard(state)) {
                    // 旧档每张用 2 秒。只缩短翻牌前的空档，同步平移行动时刻，保留翻转与末尾观察进度。
                    int duration = progress.contains("RunoutCardMs") ? integer(progress, "RunoutCardMs") : 2_000;
                    if (duration != 2_000 && duration != HoldemMotion.RUNOUT_CARD_MILLIS) throw invalid("RunoutCardMs");
                    int trim = Math.min(Math.max(0, elapsed), duration - HoldemMotion.RUNOUT_CARD_MILLIS);
                    if (trim > 0) {
                        elapsed -= trim;
                        recent.replaceAll(row -> row.earlier(trim));
                    }
                }
                return HoldemSession.restore(tableId, id, members, names, roster, state, notified, clock, settled, dirty,
                        motion(progress).withEvents(members.size(), false, recent), elapsed);
            } else {
                session = HoldemSession.restore(tableId, id, members, names, roster, state, notified, clock, settled, dirty);
            }
            if (!recent.isEmpty()) session.restoreRecent(recent);
            return session;
        } catch (IllegalArgumentException | IllegalStateException ex) {
            throw invalid(ex.getMessage());
        }
    }

    private static boolean singleRunoutCard(HoldemSnapshot state) {
        return state.phase() == Phase.SHOWDOWN && state.boardSize() >= 4
                && state.boardSize() > state.round().boardSize();
    }

    private static CompoundTag presentation(HoldemMotion motion, int elapsed) {
        var tag = new CompoundTag();
        tag.putInt("ElapsedMs", elapsed);
        tag.putBoolean("Dealing", motion.dealing());
        tag.putInt("FromBoard", motion.fromBoard());
        tag.putInt("Pusher", motion.pusher());
        tag.putInt("Added", motion.added());
        tag.putInt("RefundSeat", motion.refundSeat());
        tag.putInt("Refund", motion.refundAmount());
        var collecting = new CompoundTag();
        motion.collecting().forEach((seat, amount) -> collecting.putInt(seat.toString(), amount));
        tag.put("Collecting", collecting);
        return tag;
    }

    private static HoldemMotion motion(CompoundTag tag) throws SnapshotException {
        if (!tag.contains("Collecting", Tag.TAG_COMPOUND)) throw invalid("Collecting");
        var entries = tag.getCompound("Collecting");
        if (entries.size() > 8) throw invalid("Collecting");
        var collecting = new HashMap<Integer, Integer>();
        for (String key : entries.getAllKeys()) {
            int seat = Integer.parseInt(key);
            if (!Integer.toString(seat).equals(key)) throw invalid("Seat");
            collecting.put(seat, integer(entries, key));
        }
        return new HoldemMotion(bool(tag, "Dealing"), integer(tag, "FromBoard"), integer(tag, "Pusher"),
                integer(tag, "Added"), collecting, integer(tag, "RefundSeat"), integer(tag, "Refund"));
    }

    private static int integer(CompoundTag tag, String key) throws SnapshotException {
        if (!tag.contains(key, Tag.TAG_INT)) throw invalid(key);
        return tag.getInt(key);
    }

    private static UUID uuid(CompoundTag tag, String key) throws SnapshotException {
        if (!tag.hasUUID(key)) throw invalid(key);
        return tag.getUUID(key);
    }

    private static boolean bool(CompoundTag tag, String key) throws SnapshotException {
        if (!tag.contains(key, Tag.TAG_BYTE) || tag.getByte(key) < 0 || tag.getByte(key) > 1) throw invalid(key);
        return tag.getBoolean(key);
    }

    private static SnapshotException invalid(String message) {
        return new SnapshotException(Reason.CORRUPTED, "Invalid Texas Hold'em snapshot: " + message);
    }
}
