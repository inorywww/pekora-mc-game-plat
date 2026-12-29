package dev.gameplat.common.game.texasholdem.network;

import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

final class HoldemCodec {
    private static final int MAX_SEATS = 8;
    private HoldemCodec() {}

    static void writeBoard(FriendlyByteBuf out, HoldemState state) {
        out.writeUUID(state.tableId());
        out.writeUUID(state.roundId());
        out.writeVarInt(state.actor());
        out.writeVarInt(state.seconds());
        out.writeBoolean(state.paused());
        var motion = state.motion();
        out.writeBoolean(motion.dealing());
        out.writeByte(motion.fromBoard());
        out.writeVarInt(motion.pusher());
        out.writeVarInt(motion.added());
        out.writeMap(motion.collecting(), FriendlyByteBuf::writeVarInt, FriendlyByteBuf::writeVarInt);
        out.writeVarInt(motion.refundSeat());
        out.writeVarInt(motion.refundAmount());
        out.writeByte(motion.seats());
        out.writeBoolean(motion.runout());
        out.writeCollection(motion.actions(), HoldemAction::write);
        var v = state.view();
        out.writeVarInt(v.handNumber());
        out.writeVarInt(v.handLimit());
        out.writeVarInt(v.dealer());
        out.writeVarInt(v.smallBlind());
        out.writeVarInt(v.bigBlind());
        out.writeVarInt(v.pot());
        cards(out, v.board());
        out.writeVarInt(v.seats().size());
        for (var row : v.seats()) {
            out.writeVarInt(row.seatId());
            out.writeByte(row.chairIndex());
            out.writeVarInt(row.balance());
            out.writeVarInt(row.invested());
            out.writeVarInt(row.paidThisRound());
            out.writeBoolean(row.folded());
            out.writeUtf(state.names().get(row.seatId()), 64);
        }
        var drivers = state.drivers();
        out.writeMap(drivers.computers(), FriendlyByteBuf::writeVarInt, FriendlyByteBuf::writeEnum);
        out.writeCollection(drivers.maids(), FriendlyByteBuf::writeVarInt);
        out.writeCollection(drivers.managed(), FriendlyByteBuf::writeVarInt);
        out.writeCollection(drivers.absent(), FriendlyByteBuf::writeVarInt);
        out.writeCollection(drivers.missingChairs(), FriendlyByteBuf::writeVarInt);
    }

    private static Set<Integer> seatIds(FriendlyByteBuf in) {
        var seats = new HashSet<Integer>();
        for (int n = count(in, MAX_SEATS); n > 0; n--) {
            if (!seats.add(in.readVarInt())) throw new IllegalArgumentException("Duplicate seat");
        }
        return seats;
    }

    static HoldemState readBoard(FriendlyByteBuf in, ResourceLocation dimension, BlockPos center) {
        var table = in.readUUID();
        var round = in.readUUID();
        int actor = in.readVarInt(), seconds = in.readVarInt();
        boolean paused = in.readBoolean();
        var motion = new HoldemMotion(in.readBoolean(), in.readByte(), in.readVarInt(), in.readVarInt(),
                bySeat(in, in::readVarInt), in.readVarInt(), in.readVarInt());
        int count = in.readUnsignedByte();
        boolean runout = in.readBoolean();
        var recent = new ArrayList<HoldemAction>();
        for (int n = count(in, 4); n > 0; n--) recent.add(HoldemAction.read(in));
        motion = motion.withEvents(count, runout, recent);
        int hand = in.readVarInt(), limit = in.readVarInt(), dealer = in.readVarInt();
        int small = in.readVarInt(), big = in.readVarInt(), pot = in.readVarInt();
        var board = cards(in, 5);
        var names = new HashMap<Integer, String>();
        var seats = new ArrayList<HoldemView.Seat>();
        for (int n = count(in, MAX_SEATS); n > 0; n--) {
            int seat = in.readVarInt();
            seats.add(new HoldemView.Seat(seat, in.readByte(), in.readVarInt(), in.readVarInt(),
                    in.readVarInt(), in.readBoolean()));
            names.put(seat, in.readUtf(64));
        }
        var view = new HoldemView(hand, limit, dealer, small, big, pot, seats, board, List.of(), Map.of(),
                Optional.empty(), Optional.empty());
        var drivers = new HoldemDrivers(bySeat(in, () -> in.readEnum(ComputerAppearance.class)),
                seatIds(in), Map.of(), seatIds(in), seatIds(in), seatIds(in));
        return new HoldemState(dimension, center, table, round, view, names, -1, actor, seconds, paused,
                false, false, 0, 0, Optional.empty(), false, motion, drivers, false, false);
    }

    static void writePersonal(FriendlyByteBuf out, HoldemState s) {
        out.writeResourceLocation(s.dimension());
        out.writeBlockPos(s.center());
        writeBoard(out, s);
        out.writeVarInt(s.self());
        out.writeBoolean(s.canResume());
        out.writeBoolean(s.canClear());
        out.writeLong(s.revision());
        out.writeLong(s.token());
        out.writeVarInt(s.ready().count());
        out.writeVarInt(s.ready().total());
        out.writeBoolean(s.ready().self());
        out.writeBoolean(s.confirming());
        out.writeBoolean(s.needsMaidReplacement());
        out.writeBoolean(s.confirmingReplacement());
        out.writeMap(s.drivers().maidIds(), FriendlyByteBuf::writeVarInt, FriendlyByteBuf::writeUUID);
        out.writeOptional(s.decision(), HoldemCodec::writeDecision);
        var view = s.view();
        cards(out, view.ownCards());
        out.writeMap(view.showdown(), FriendlyByteBuf::writeVarInt, HoldemCodec::cards);
        out.writeOptional(view.result(), HoldemCodec::writeResult);
        out.writeOptional(view.score(), (buf, score) -> {
            buf.writeVarInt(score.hands());
            buf.writeEnum(score.reason());
            buf.writeMap(score.balances(), FriendlyByteBuf::writeVarInt, FriendlyByteBuf::writeVarInt);
            buf.writeMap(score.net(), FriendlyByteBuf::writeVarInt, FriendlyByteBuf::writeVarInt);
        });
    }

    static HoldemState readPersonal(FriendlyByteBuf in) {
        var s = readBoard(in, in.readResourceLocation(), in.readBlockPos());
        var v = s.view();
        int self = in.readVarInt();
        boolean resume = in.readBoolean(), clear = in.readBoolean();
        long revision = in.readLong(), token = in.readLong();
        var ready = new HoldemReady(in.readVarInt(), in.readVarInt(), in.readBoolean());
        boolean confirming = in.readBoolean(), needsReplacement = in.readBoolean(), replacing = in.readBoolean();
        var d = s.drivers();
        var drivers = new HoldemDrivers(d.computers(), d.maids(), bySeat(in, in::readUUID),
                d.managed(), d.absent(), d.missingChairs());
        var decision = in.readOptional(buf -> readDecision(buf, self));
        var own = cards(in, 2);
        var shown = bySeat(in, () -> cards(in, 2));
        var result = in.readOptional(buf -> readResult(buf, v.board(), shown, s.motion().runout()));
        var score = in.readOptional(buf -> new MatchScore(buf.readVarInt(), buf.readEnum(MatchScore.Reason.class),
                bySeat(buf, buf::readVarInt), bySeat(buf, buf::readVarInt)));
        var view = new HoldemView(v.handNumber(), v.handLimit(), v.dealer(), v.smallBlind(), v.bigBlind(),
                v.pot(), v.seats(), v.board(), own, shown, result, score);
        return new HoldemState(s.dimension(), s.center(), s.tableId(), s.roundId(), view, s.names(), self,
                s.actor(), s.seconds(), s.paused(), resume, clear, revision, token, decision, confirming, s.motion(),
                drivers, needsReplacement, replacing, ready);
    }

    private static void writeDecision(FriendlyByteBuf out, BetDecision decision) {
        out.writeLong(decision.id());
        var a = decision.amounts();
        out.writeVarInt(a.paid());
        out.writeVarInt(a.balance());
        out.writeVarInt(a.toMatch());
        out.writeVarInt(a.increment());
        out.writeVarInt(a.pot());
        out.writeBoolean(a.raiseRight());
    }

    private static BetDecision readDecision(FriendlyByteBuf in, int seat) {
        return new BetDecision(in.readLong(), seat, new BetOptions(in.readVarInt(), in.readVarInt(), in.readVarInt(),
                in.readVarInt(), in.readVarInt(), in.readBoolean()));
    }

    private static void writeResult(FriendlyByteBuf out, HandResult result) {
        out.writeVarInt(result.readingMillis());
        out.writeVarInt(result.pools().size());
        for (var pool : result.pools()) {
            var pot = pool.pot();
            out.writeVarInt(pot.amount());
            out.writeCollection(pot.eligible(), FriendlyByteBuf::writeVarInt);
            out.writeMap(pot.awards(), FriendlyByteBuf::writeVarInt, FriendlyByteBuf::writeVarInt);
        }
        out.writeMap(result.changes(), FriendlyByteBuf::writeVarInt, (buf, change) -> {
            buf.writeVarInt(change.invested());
            buf.writeVarInt(change.refund());
            buf.writeVarInt(change.won());
            buf.writeVarInt(change.net());
            buf.writeVarInt(change.balance());
        });
    }

    private static HandResult readResult(FriendlyByteBuf in, List<HoldemCard> board,
                                         Map<Integer, List<HoldemCard>> shown, boolean revealed) {
        int reading = in.readVarInt();
        var pools = new ArrayList<HandResult.Pool>();
        var values = new HashMap<Integer, BestFive>();
        for (int n = count(in, MAX_SEATS); n > 0; n--) {
            int amount = in.readVarInt();
            var eligible = new ArrayList<Integer>();
            for (int m = count(in, MAX_SEATS); m > 0; m--) eligible.add(in.readVarInt());
            var pot = new Pot(amount, eligible, bySeat(in, in::readVarInt));
            // 只用公开亮牌定位同牌型比较时长，每席只算一次。获奖金额和资格始终来自服务端。
            if (eligible.size() > 1) {
                for (int seat : eligible) {
                    if (values.containsKey(seat)) continue;
                    var hole = shown.get(seat);
                    if (hole == null || hole.size() != 2) throw new IllegalArgumentException("Missing showdown");
                    var seven = new ArrayList<>(board);
                    seven.addAll(hole);
                    values.put(seat, BestFive.evaluate(seven));
                }
            }
            pools.add(HandResult.Pool.from(pot, values));
        }
        return new HandResult(pools, bySeat(in, () -> new HandResult.Change(in.readVarInt(), in.readVarInt(),
                in.readVarInt(), in.readVarInt(), in.readVarInt())), reading, revealed);
    }

    private static void cards(FriendlyByteBuf out, List<HoldemCard> cards) {
        out.writeCollection(cards, (buf, card) -> buf.writeUtf(card.id(), 16));
    }

    private static List<HoldemCard> cards(FriendlyByteBuf in, int max) {
        var cards = new ArrayList<HoldemCard>();
        for (int n = count(in, max); n > 0; n--) cards.add(HoldemCard.fromId(in.readUtf(16)));
        return List.copyOf(cards);
    }

    private static <T> Map<Integer, T> bySeat(FriendlyByteBuf in, Supplier<T> value) {
        var result = new HashMap<Integer, T>();
        for (int n = count(in, MAX_SEATS); n > 0; n--) {
            if (result.put(in.readVarInt(), value.get()) != null) throw new IllegalArgumentException("Duplicate seat");
        }
        return result;
    }

    private static int count(FriendlyByteBuf in, int max) {
        int count = in.readVarInt();
        if (count < 0 || count > max) throw new IllegalArgumentException("Invalid list length");
        return count;
    }
}
