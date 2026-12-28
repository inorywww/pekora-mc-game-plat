package dev.gameplat.common.game.doudizhu.network;

import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.Settlement;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** 公开桌面与私人视图各走独立的消息，公开编码入口无法取得任何手牌。 */
public final class PokerCodec {
    private PokerCodec() {}

    static void cards(FriendlyByteBuf out, List<PokerCard> cards) {
        out.writeVarInt(cards.size());
        for (var card : cards) out.writeUtf(card.id(), 24);
    }

    static List<PokerCard> cards(FriendlyByteBuf in) {
        int size = size(in, PokerDeal.MAX_HAND_SIZE);
        var result = new ArrayList<PokerCard>(size);
        for (int i = 0; i < size; i++) result.add(PokerCard.fromId(in.readUtf(24)));
        return List.copyOf(result);
    }

    private static int size(FriendlyByteBuf in, int max) {
        int n = in.readVarInt();
        if (n < 0 || n > max) throw new IllegalArgumentException("Invalid doudizhu list length");
        return n;
    }

    public static void writeTable(DoudizhuTableUpdate update, FriendlyByteBuf out) {
        out.writeResourceLocation(update.dimension());
        out.writeBlockPos(update.center());
        out.writeBoolean(update.board().isPresent());
        update.board().ifPresent(b -> {
            board(out, b);
            out.writeBoolean(update.newDeal());
            out.writeEnum(update.spring());
        });
    }

    public static DoudizhuTableUpdate readTable(FriendlyByteBuf in) {
        var dimension = in.readResourceLocation();
        var center = in.readBlockPos();
        if (!in.readBoolean()) return new DoudizhuTableUpdate(dimension, center, Optional.empty());
        return new DoudizhuTableUpdate(dimension, center, Optional.of(board(in, dimension, center)),
                in.readBoolean(), in.readEnum(Settlement.Spring.class));
    }

    private static void board(FriendlyByteBuf out, DoudizhuBoard b) {
        out.writeUUID(b.tableId());
        out.writeUUID(b.roundId());
        out.writeUtf(b.phase(), 24);
        out.writeBoolean(b.paused());
        out.writeVarInt(b.seconds());
        out.writeVarInt(b.landlord());
        out.writeVarInt(b.candidate());
        out.writeVarInt(b.multiplier());
        out.writeVarInt(b.bombs());
        cards(out, b.bottom());
        cards(out, b.target());
        for (var seat : b.seats()) {
            out.writeVarInt(seat.id());
            out.writeByte(seat.chair());
            out.writeUtf(seat.name(), 64);
            out.writeByte(seat.count());
            out.writeBoolean(seat.acting());
            out.writeBoolean(seat.chosen());
            out.writeByte(seat.doubled());
            out.writeUtf(seat.bid(), 24);
            cards(out, seat.cards());
            out.writeBoolean(seat.passed());
            out.writeUtf(seat.presence(), 16);
            out.writeOptional(seat.managedPlayer(), FriendlyByteBuf::writeUUID);
            out.writeBoolean(seat.maid());
        }
    }

    private static DoudizhuBoard board(FriendlyByteBuf in, ResourceLocation dimension, BlockPos center) {
        var table = in.readUUID();
        var round = in.readUUID();
        var phase = in.readUtf(24);
        boolean paused = in.readBoolean();
        int seconds = in.readVarInt(), landlord = in.readVarInt(), candidate = in.readVarInt();
        int multiplier = in.readVarInt(), bombs = in.readVarInt();
        var bottom = cards(in);
        var target = cards(in);
        // 消息固定三席，物理椅号却可取四个值，不能用人数校验椅号。
        var seats = new ArrayList<DoudizhuBoard.Seat>(Doudizhu.GAME.maxPlayers());
        int occupied = 0;
        for (int i = 0; i < Doudizhu.GAME.maxPlayers(); i++) {
            int id = in.readVarInt(), chair = in.readByte();
            if (!Doudizhu.CHAIRS.contains(chair) || (occupied & (1 << chair)) != 0) {
                throw new IllegalArgumentException("Invalid or duplicate doudizhu chair: " + chair);
            }
            occupied |= 1 << chair;
            seats.add(new DoudizhuBoard.Seat(id, chair, in.readUtf(64), in.readByte(),
                    in.readBoolean(), in.readBoolean(), in.readByte(), in.readUtf(24), cards(in),
                    in.readBoolean(), in.readUtf(16), in.readOptional(FriendlyByteBuf::readUUID), in.readBoolean()));
        }
        return new DoudizhuBoard(dimension, center, table, round, phase, paused, seconds, landlord,
                candidate, multiplier, bombs, bottom, target, List.copyOf(seats));
    }

    public static void writeView(DoudizhuUpdate update, FriendlyByteBuf out) {
        out.writeBoolean(update.open());
        out.writeBoolean(update.view().isPresent());
        if (update.view().isEmpty()) return;
        var v = update.view().get();
        out.writeResourceLocation(v.board().dimension());
        out.writeBlockPos(v.board().center());
        board(out, v.board());
        out.writeVarInt(v.self());
        // 与公开席位顺序对齐，不向附近桌面或管理面板发送女仆实体 UUID。
        if (v.self() >= 0) {
            for (var seat : v.board().seats()) {
                if (seat.maid()) {
                    out.writeOptional(Optional.ofNullable(v.maidIds().get(seat.id())), FriendlyByteBuf::writeUUID);
                }
            }
        }
        cards(out, v.hand());
        out.writeVarInt(v.actions().size());
        for (var action : v.actions()) out.writeEnum(action);
        out.writeLong(v.window());
        out.writeLong(v.revision());
        out.writeBoolean(v.canResume());
        out.writeBoolean(v.needsMaidReplacement());
        out.writeBoolean(v.canYield());
        out.writeBoolean(v.canClear());
        out.writeVarInt(v.replacements().size());
        for (int seat : v.replacements()) out.writeVarInt(seat);
        out.writeBoolean(v.result().isPresent());
        v.result().ifPresent(result -> {
            out.writeVarInt(result.bid());
            out.writeBoolean(result.rocket());
            out.writeEnum(result.spring());
            out.writeVarInt(v.points().size());
            v.points().forEach((seat, delta) -> {
                out.writeVarInt(seat);
                out.writeVarInt(delta);
            });
        });
        if (v.timedDecision()) out.writeVarInt(update.elapsedInSecond());
    }

    public static DoudizhuUpdate readView(FriendlyByteBuf in) {
        boolean open = in.readBoolean();
        if (!in.readBoolean()) return new DoudizhuUpdate(Optional.empty(), open);
        var board = board(in, in.readResourceLocation(), in.readBlockPos());
        int self = in.readVarInt();
        var maidIds = new HashMap<Integer, UUID>();
        if (self >= 0) {
            for (var seat : board.seats()) {
                if (seat.maid()) in.readOptional(FriendlyByteBuf::readUUID).ifPresent(id -> maidIds.put(seat.id(), id));
            }
        }
        var hand = cards(in);
        var actions = new ArrayList<Action>();
        for (int n = size(in, Action.values().length); n > 0; n--) actions.add(in.readEnum(Action.class));
        long window = in.readLong(), revision = in.readLong();
        boolean resume = in.readBoolean(), replaceMaid = in.readBoolean();
        boolean yieldSeat = in.readBoolean(), clear = in.readBoolean();
        var replacements = new ArrayList<Integer>();
        for (int n = size(in, 3); n > 0; n--) replacements.add(in.readVarInt());
        Optional<DoudizhuView.Result> result = Optional.empty();
        if (in.readBoolean()) {
            int bid = in.readVarInt();
            boolean rocket = in.readBoolean();
            var spring = in.readEnum(Settlement.Spring.class);
            var points = new HashMap<Integer, Integer>();
            for (int n = size(in, 3); n > 0; n--) points.put(in.readVarInt(), in.readVarInt());
            if (points.size() != 3 || board.seats().stream().anyMatch(s -> !points.containsKey(s.id()))) {
                throw new IllegalArgumentException("Invalid result seats");
            }
            result = Optional.of(new DoudizhuView.Result(points, bid, rocket, spring));
        }
        var view = new DoudizhuView(board, self, hand, Set.copyOf(actions),
                window, revision, resume, yieldSeat, clear, List.copyOf(replacements), result, replaceMaid, maidIds);
        return new DoudizhuUpdate(Optional.of(view), open, view.timedDecision() ? in.readVarInt() : 0);
    }
}
