package dev.gameplat.common.game.texasholdem.persistence;

import dev.gameplat.common.game.ComputerNbt;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.engine.SnapshotException.Reason;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Phase;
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
            return HoldemSession.restore(tableId, uuid(tag, "RoundId"), members, names, roster, state,
                    bool(tag, "ResultNotified"), clock, settled, dirty);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            throw invalid(ex.getMessage());
        }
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
