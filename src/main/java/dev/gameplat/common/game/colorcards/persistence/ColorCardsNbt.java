package dev.gameplat.common.game.colorcards.persistence;

import dev.gameplat.common.game.ComputerNbt;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.OpenDecision;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.PendingWheel;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.PendingWild;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.SeatState;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.SnapshotException.Reason;
import dev.gameplat.engine.room.ChairOrder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import javax.annotation.Nullable;

/**
 * 四色牌对局会话与方块实体 NBT 的纯转换器。
 * 使用稳定格式版本、游戏 ID 与卡片/颜色键名，不依赖翻译文本或枚举序号。
 */
public final class ColorCardsNbt {
    private static final ComputerNbt COMPUTERS = new ComputerNbt(4, 5);
    public static final String KEY_FORMAT_VERSION = "FormatVersion";
    private static final String KEY_GAME_ID = "GameId";
    private static final String KEY_ROUND_ID = "RoundId";
    private static final String KEY_SEATS = "Seats";
    private static final String KEY_SEAT = "Seat";
    private static final String KEY_CHAIR = "Chair";
    private static final String KEY_OPERATOR = "Operator";
    private static final String KEY_HAND = "Hand";
    private static final String KEY_SEAT_HISTORY = "SeatHistory";
    private static final String KEY_PLAYER = "Player";
    private static final String KEY_PLAYER_NAMES = "PlayerNames";
    private static final String KEY_NAME = "Name";
    private static final String KEY_STOCK = "Stock";
    private static final String KEY_DISCARDS = "Discards";
    private static final String KEY_TOP_CARD = "TopCard";
    private static final String KEY_LIGHTNING_CARD = "LightningCard";
    private static final String KEY_CURRENT_COLOR = "CurrentColor";
    private static final String KEY_LIGHTNING_COLOR = "LightningColor";
    private static final String KEY_TURN_NUMBER = "TurnNumber";
    private static final String KEY_ACTING_SEAT = "ActingSeat";
    private static final String KEY_TURN_SKIPPED = "TurnSkipped";
    private static final String KEY_CLOCKWISE = "Clockwise";
    private static final String KEY_BONUS = "Bonus";
    private static final String KEY_PENALTY = "PenaltyAmount";
    private static final String KEY_LIGHTNING_POWER = "LightningPower";
    private static final String KEY_LIGHTNING_HIT = "LightningHit";
    private static final String KEY_PENDING_WILD = "PendingWild";
    private static final String KEY_CARD = "Card";
    private static final String KEY_DRAWN_CHOICE = "DrawnChoice";
    private static final String KEY_DECISION_SEQ = "DecisionSequence";
    private static final String KEY_OPEN_DECISION = "OpenDecision";
    private static final String KEY_NUMBER = "Number";
    private static final String KEY_TIMEOUT = "Timeout";
    private static final String KEY_ELAPSED_MS = "ElapsedMs";
    private static final String KEY_LIMIT_MS = "LimitMs";
    private static final String KEY_BLOCKED = "ConsecutiveBlocked";
    private static final String KEY_DURATION_MS = "DurationMs";
    private static final String KEY_SHUFFLE_SEED = "ShuffleSeed";
    private static final String KEY_LIGHTNING_SEED = "LightningSeed";
    private static final String KEY_COLOR_CHOICE_SEED = "ColorChoiceSeed";
    private static final String KEY_WHEEL_SEED = "WheelSeed";
    private static final String KEY_PENDING_WHEEL = "PendingWheel";
    private static final String KEY_TARGET = "Target";
    private static final String KEY_SECTOR = "Sector";
    private static final String KEY_ROLLED = "Rolled";
    private static final String KEY_POWER = "Power";
    private static final String KEY_STALEMATE = "Stalemate";
    private static final String KEY_WINNER = "Winner";
    private static final String KEY_ANNOUNCE_SEQ = "AnnounceSeq";
    private static final String KEY_ANNOUNCED_PLAYER = "AnnouncedPlayer";

    public record Decoded(ColorCardsSave save, Map<Integer, Integer> seatChairs, Map<UUID, String> playerNames,
                          long announceSeq, @Nullable UUID announcedPlayer, ComputerRoster computers) {}

    private ColorCardsNbt() {}

    public static CompoundTag write(ColorCardsSession session) {
        ColorCardsSave save = session.exportSave();
        Map<Integer, Integer> chairs = session.seatChairs();
        CompoundTag tag = new CompoundTag();
        COMPUTERS.write(tag, session, save.formatVersion());
        tag.putString(KEY_GAME_ID, ColorCards.GAME.id().value());
        tag.putUUID(KEY_ROUND_ID, save.roundId());

        ListTag seatsTag = new ListTag();
        for (SeatState seat : save.seats()) {
            CompoundTag s = new CompoundTag();
            s.putInt(KEY_SEAT, seat.seat());
            Integer chair = chairs.get(seat.seat());
            s.putInt(KEY_CHAIR, chair == null ? seat.seat() : chair);
            seat.operator().ifPresent(id -> s.putUUID(KEY_OPERATOR, id));
            s.put(KEY_HAND, writeStrings(seat.hand()));
            seatsTag.add(s);
        }
        tag.put(KEY_SEATS, seatsTag);

        ListTag historyTag = new ListTag();
        for (var entry : save.seatHistory().entrySet()) {
            CompoundTag h = new CompoundTag();
            h.putUUID(KEY_PLAYER, entry.getKey());
            h.putInt(KEY_SEAT, entry.getValue());
            historyTag.add(h);
        }
        tag.put(KEY_SEAT_HISTORY, historyTag);

        ListTag namesTag = new ListTag();
        for (var entry : session.playerNames().entrySet()) {
            CompoundTag n = new CompoundTag();
            n.putUUID(KEY_PLAYER, entry.getKey());
            n.putString(KEY_NAME, entry.getValue());
            namesTag.add(n);
        }
        tag.put(KEY_PLAYER_NAMES, namesTag);

        tag.put(KEY_STOCK, writeStrings(save.stock()));
        tag.put(KEY_DISCARDS, writeStrings(save.discards()));
        tag.putString(KEY_TOP_CARD, save.topCard());
        save.lightningCard().ifPresent(id -> tag.putString(KEY_LIGHTNING_CARD, id));
        tag.putString(KEY_CURRENT_COLOR, colorKey(save.currentColor()));
        tag.putString(KEY_LIGHTNING_COLOR, colorKey(save.lightningColor()));
        tag.putLong(KEY_TURN_NUMBER, save.turnNumber());
        tag.putInt(KEY_ACTING_SEAT, save.actingSeat());
        tag.putBoolean(KEY_TURN_SKIPPED, save.turnSkipped());
        tag.putBoolean(KEY_CLOCKWISE, save.clockwise());
        tag.putBoolean(KEY_BONUS, save.bonus());
        tag.putInt(KEY_PENALTY, save.penaltyAmount());
        tag.putInt(KEY_LIGHTNING_POWER, save.lightningPower());
        tag.putBoolean(KEY_LIGHTNING_HIT, save.lightningHit());

        save.pendingWild().ifPresent(pw -> {
            CompoundTag p = new CompoundTag();
            p.putInt(KEY_SEAT, pw.seat());
            p.putString(KEY_CARD, pw.cardId());
            tag.put(KEY_PENDING_WILD, p);
        });
        save.drawnChoice().ifPresent(id -> tag.putString(KEY_DRAWN_CHOICE, id));
        tag.putLong(KEY_DECISION_SEQ, save.decisionSequence());
        save.openDecision().ifPresent(open -> {
            CompoundTag o = new CompoundTag();
            o.putLong(KEY_NUMBER, open.number());
            o.putInt(KEY_SEAT, open.seat());
            o.putString(KEY_TIMEOUT, open.timeoutKind());
            o.putLong(KEY_ELAPSED_MS, open.elapsedMillis());
            o.putLong(KEY_LIMIT_MS, open.limitMillis());
            o.putLong(KEY_DURATION_MS, open.durationMillis());
            if (open.blocked() > 0) o.putInt(KEY_BLOCKED, open.blocked());
            tag.put(KEY_OPEN_DECISION, o);
        });

        tag.putLong(KEY_SHUFFLE_SEED, save.shuffleSeed());
        tag.putLong(KEY_LIGHTNING_SEED, save.lightningSeed());
        tag.putLong(KEY_COLOR_CHOICE_SEED, save.colorChoiceSeed());
        if (save.formatVersion() == ColorCardsSave.versionForDeck(StandardDeck.WHEEL)) {
            tag.putLong(KEY_WHEEL_SEED, save.wheelSeed());
            save.pendingWheel().ifPresent(wheel -> {
                CompoundTag p = new CompoundTag();
                p.putInt(KEY_TARGET, wheel.target());
                p.putInt(KEY_SECTOR, wheel.sector());
                p.putString(KEY_ROLLED, colorKey(wheel.rolled()));
                p.putInt(KEY_POWER, wheel.power());
                tag.put(KEY_PENDING_WHEEL, p);
            });
        }
        tag.putBoolean(KEY_STALEMATE, save.stalemate());
        save.winner().ifPresent(w -> tag.putInt(KEY_WINNER, w));
        tag.putLong(KEY_ANNOUNCE_SEQ, session.announceSeq());
        session.announcedPlayer().ifPresent(id -> tag.putUUID(KEY_ANNOUNCED_PLAYER, id));
        return tag;
    }

    public static ColorCardsSession restore(UUID tableId, CompoundTag tag, LongSupplier clock,
                                            Runnable onSettled, Runnable onDirty) throws SnapshotException {
        var decoded = read(tag);
        return ColorCardsSession.restore(tableId, decoded.save(), decoded.seatChairs(), decoded.playerNames(),
                decoded.announceSeq(), decoded.announcedPlayer(), decoded.computers(), clock, onSettled, onDirty);
    }

    public static Decoded read(CompoundTag tag) throws SnapshotException {
        if (tag == null || !tag.contains(KEY_FORMAT_VERSION, Tag.TAG_INT)) {
            throw new SnapshotException(Reason.CORRUPTED, "Missing FormatVersion");
        }
        // v4 和 v5 只扩展宿主的参赛阵容，牌组、规则与时钟仍使用转盘版 v3。
        int format = tag.getInt(KEY_FORMAT_VERSION);
        int version = COMPUTERS.mixed(format) ? ColorCardsSave.versionForDeck(StandardDeck.WHEEL) : format;
        boolean wheelDeck = ColorCardsSave.deckForVersion(version) == StandardDeck.WHEEL;
        if (!wheelDeck && (tag.contains(KEY_WHEEL_SEED) || tag.contains(KEY_PENDING_WHEEL))) {
            throw new SnapshotException(Reason.CORRUPTED, "Wheel data in a shield snapshot");
        }
        if (wheelDeck) validateWheelFields(tag);
        String gameId = requireString(tag, KEY_GAME_ID);
        if (!ColorCards.GAME.id().value().equals(gameId)) {
            throw new SnapshotException(Reason.CORRUPTED, "Unexpected GameId: " + gameId);
        }
        UUID roundId = requireUuid(tag, KEY_ROUND_ID);

        if (!tag.contains(KEY_SEATS, Tag.TAG_LIST)) {
            throw new SnapshotException(Reason.CORRUPTED, "Missing Seats list");
        }
        ListTag seatsTag = tag.getList(KEY_SEATS, Tag.TAG_COMPOUND);
        if (!ColorCards.GAME.supportsPlayerCount(seatsTag.size())) {
            throw new SnapshotException(Reason.CORRUPTED, "Invalid seat count: " + seatsTag.size());
        }
        List<SeatState> seats = new ArrayList<>(seatsTag.size());
        Map<Integer, Integer> seatChairs = new HashMap<>(seatsTag.size());
        Map<Integer, UUID> operators = new HashMap<>(seatsTag.size());
        Set<Integer> usedChairs = new HashSet<>(seatsTag.size());
        for (int i = 0; i < seatsTag.size(); i++) {
            CompoundTag s = seatsTag.getCompound(i);
            int seatId = requireInt(s, KEY_SEAT);
            int chair = requireInt(s, KEY_CHAIR);
            if (chair < 0 || chair >= ChairOrder.CAPACITY || !usedChairs.add(chair)) {
                throw new SnapshotException(Reason.CORRUPTED, "Invalid or duplicate chair index: " + chair);
            }
            Optional<UUID> operator = s.hasUUID(KEY_OPERATOR)
                    ? Optional.of(s.getUUID(KEY_OPERATOR)) : Optional.empty();
            List<String> hand = requireStrings(s, KEY_HAND);
            seats.add(new SeatState(seatId, operator, hand));
            operator.ifPresent(id -> operators.put(seatId, id));
            seatChairs.put(seatId, chair);
        }

        Map<UUID, Integer> seatHistory = new HashMap<>();
        if (tag.contains(KEY_SEAT_HISTORY, Tag.TAG_LIST)) {
            ListTag historyTag = tag.getList(KEY_SEAT_HISTORY, Tag.TAG_COMPOUND);
            for (int i = 0; i < historyTag.size(); i++) {
                CompoundTag h = historyTag.getCompound(i);
                seatHistory.put(requireUuid(h, KEY_PLAYER), requireInt(h, KEY_SEAT));
            }
        }

        Map<UUID, String> playerNames = new HashMap<>();
        if (tag.contains(KEY_PLAYER_NAMES, Tag.TAG_LIST)) {
            ListTag namesTag = tag.getList(KEY_PLAYER_NAMES, Tag.TAG_COMPOUND);
            for (int i = 0; i < namesTag.size(); i++) {
                CompoundTag n = namesTag.getCompound(i);
                if (n.hasUUID(KEY_PLAYER) && n.contains(KEY_NAME, Tag.TAG_STRING)) {
                    String name = n.getString(KEY_NAME);
                    // 与公开席位的 writeUtf 上限一致，避免坏档通过加载后在每次同步时断开客户端。
                    if (name.length() > 64) throw new SnapshotException(Reason.CORRUPTED, "Player name too long");
                    playerNames.put(n.getUUID(KEY_PLAYER), name);
                }
            }
        }

        List<String> stock = requireStrings(tag, KEY_STOCK);
        List<String> discards = requireStrings(tag, KEY_DISCARDS);
        String topCard = requireString(tag, KEY_TOP_CARD);
        Optional<String> lightningCard = tag.contains(KEY_LIGHTNING_CARD, Tag.TAG_STRING)
                ? Optional.of(tag.getString(KEY_LIGHTNING_CARD)) : Optional.empty();
        CardColor currentColor = parseColor(requireString(tag, KEY_CURRENT_COLOR));
        CardColor lightningColor = parseColor(requireString(tag, KEY_LIGHTNING_COLOR));

        long turnNumber = requireLong(tag, KEY_TURN_NUMBER);
        int actingSeat = requireInt(tag, KEY_ACTING_SEAT);
        boolean turnSkipped = tag.getBoolean(KEY_TURN_SKIPPED);
        boolean clockwise = tag.contains(KEY_CLOCKWISE, Tag.TAG_BYTE)
                ? tag.getBoolean(KEY_CLOCKWISE)
                : throwCorrupt("Missing Clockwise");
        boolean bonus = tag.getBoolean(KEY_BONUS);
        int penaltyAmount = requireInt(tag, KEY_PENALTY);
        int lightningPower = requireInt(tag, KEY_LIGHTNING_POWER);
        boolean lightningHit = tag.getBoolean(KEY_LIGHTNING_HIT);

        Optional<PendingWild> pendingWild = Optional.empty();
        if (tag.contains(KEY_PENDING_WILD, Tag.TAG_COMPOUND)) {
            CompoundTag p = tag.getCompound(KEY_PENDING_WILD);
            pendingWild = Optional.of(new PendingWild(requireInt(p, KEY_SEAT), requireString(p, KEY_CARD)));
        }
        Optional<String> drawnChoice = tag.contains(KEY_DRAWN_CHOICE, Tag.TAG_STRING)
                ? Optional.of(tag.getString(KEY_DRAWN_CHOICE)) : Optional.empty();
        long decisionSeq = requireLong(tag, KEY_DECISION_SEQ);

        Optional<OpenDecision> openDecision = Optional.empty();
        if (tag.contains(KEY_OPEN_DECISION, Tag.TAG_COMPOUND)) {
            CompoundTag o = tag.getCompound(KEY_OPEN_DECISION);
            openDecision = Optional.of(new OpenDecision(
                    requireLong(o, KEY_NUMBER),
                    requireInt(o, KEY_SEAT),
                    requireString(o, KEY_TIMEOUT),
                    requireLong(o, KEY_ELAPSED_MS),
                    requireLong(o, KEY_LIMIT_MS),
                    requireLong(o, KEY_DURATION_MS),
                    o.contains(KEY_BLOCKED) ? requireInt(o, KEY_BLOCKED) : 0));
        }

        long shuffleSeed = requireLong(tag, KEY_SHUFFLE_SEED);
        long lightningSeed = requireLong(tag, KEY_LIGHTNING_SEED);
        long colorChoiceSeed = requireLong(tag, KEY_COLOR_CHOICE_SEED);
        long wheelSeed = wheelDeck ? requireLong(tag, KEY_WHEEL_SEED) : 0L;
        Optional<PendingWheel> pendingWheel = Optional.empty();
        if (tag.contains(KEY_PENDING_WHEEL)) {
            CompoundTag p = tag.getCompound(KEY_PENDING_WHEEL);
            pendingWheel = Optional.of(new PendingWheel(requireInt(p, KEY_TARGET), requireInt(p, KEY_SECTOR),
                    parseColor(requireString(p, KEY_ROLLED)), requireInt(p, KEY_POWER)));
        }
        boolean stalemate = tag.getBoolean(KEY_STALEMATE);
        OptionalInt winner = tag.contains(KEY_WINNER, Tag.TAG_INT)
                ? OptionalInt.of(tag.getInt(KEY_WINNER)) : OptionalInt.empty();
        long announceSeq = tag.contains(KEY_ANNOUNCE_SEQ, Tag.TAG_LONG) ? tag.getLong(KEY_ANNOUNCE_SEQ) : 0L;
        UUID announcedPlayer = tag.hasUUID(KEY_ANNOUNCED_PLAYER) ? tag.getUUID(KEY_ANNOUNCED_PLAYER) : null;

        ColorCardsSave save = new ColorCardsSave(
                version, roundId, seats, seatHistory, stock, discards, topCard, lightningCard,
                currentColor, lightningColor, turnNumber, actingSeat, turnSkipped, clockwise, bonus,
                penaltyAmount, lightningPower, lightningHit, pendingWild, drawnChoice, decisionSeq,
                openDecision, shuffleSeed, lightningSeed, colorChoiceSeed, stalemate, winner, wheelSeed, pendingWheel);
        var computers = COMPUTERS.read(tag, format, seats.size(), operators);
        return new Decoded(save, Map.copyOf(seatChairs), Map.copyOf(playerNames), announceSeq, announcedPlayer, computers);
    }

    private static void validateWheelFields(CompoundTag tag) throws SnapshotException {
        // 错误类型不能按缺省值读成「没有汽水」「没有待决」或「没有胜者」。旧档仍沿用原有缺省规则。
        for (String key : List.of(KEY_TURN_SKIPPED, KEY_CLOCKWISE, KEY_BONUS, KEY_LIGHTNING_HIT, KEY_STALEMATE)) {
            if (!tag.contains(key, Tag.TAG_BYTE) || (tag.getByte(key) != 0 && tag.getByte(key) != 1)) {
                throw new SnapshotException(Reason.CORRUPTED, "Invalid boolean field: " + key);
            }
        }
        requireTypeIfPresent(tag, KEY_PENDING_WHEEL, Tag.TAG_COMPOUND);
        requireTypeIfPresent(tag, KEY_PENDING_WILD, Tag.TAG_COMPOUND);
        requireTypeIfPresent(tag, KEY_OPEN_DECISION, Tag.TAG_COMPOUND);
        requireTypeIfPresent(tag, KEY_DRAWN_CHOICE, Tag.TAG_STRING);
        requireTypeIfPresent(tag, KEY_LIGHTNING_CARD, Tag.TAG_STRING);
        requireTypeIfPresent(tag, KEY_WINNER, Tag.TAG_INT);
    }

    private static void requireTypeIfPresent(CompoundTag tag, String key, int type) throws SnapshotException {
        if (tag.contains(key) && !tag.contains(key, type)) {
            throw new SnapshotException(Reason.CORRUPTED, "Invalid field type: " + key);
        }
    }

    private static ListTag writeStrings(List<String> values) {
        ListTag list = new ListTag();
        for (String value : values) list.add(StringTag.valueOf(value));
        return list;
    }

    private static List<String> requireStrings(CompoundTag tag, String key) throws SnapshotException {
        if (!tag.contains(key, Tag.TAG_LIST)) {
            throw new SnapshotException(Reason.CORRUPTED, "Missing string list: " + key);
        }
        ListTag list = tag.getList(key, Tag.TAG_STRING);
        List<String> values = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) values.add(list.getString(i));
        return values;
    }

    private static String requireString(CompoundTag tag, String key) throws SnapshotException {
        if (!tag.contains(key, Tag.TAG_STRING)) {
            throw new SnapshotException(Reason.CORRUPTED, "Missing string field: " + key);
        }
        return tag.getString(key);
    }

    private static int requireInt(CompoundTag tag, String key) throws SnapshotException {
        if (!tag.contains(key, Tag.TAG_INT)) {
            throw new SnapshotException(Reason.CORRUPTED, "Missing int field: " + key);
        }
        return tag.getInt(key);
    }

    private static long requireLong(CompoundTag tag, String key) throws SnapshotException {
        if (!tag.contains(key, Tag.TAG_LONG)) {
            throw new SnapshotException(Reason.CORRUPTED, "Missing long field: " + key);
        }
        return tag.getLong(key);
    }

    private static UUID requireUuid(CompoundTag tag, String key) throws SnapshotException {
        if (!tag.hasUUID(key)) {
            throw new SnapshotException(Reason.CORRUPTED, "Missing UUID field: " + key);
        }
        return tag.getUUID(key);
    }

    private static boolean throwCorrupt(String message) throws SnapshotException {
        throw new SnapshotException(Reason.CORRUPTED, message);
    }

    private static String colorKey(CardColor color) {
        return switch (color) {
            case RED -> "red";
            case YELLOW -> "yellow";
            case BLUE -> "blue";
            case GREEN -> "green";
            case NONE -> "none";
        };
    }

    private static CardColor parseColor(String key) throws SnapshotException {
        return switch (key) {
            case "red" -> CardColor.RED;
            case "yellow" -> CardColor.YELLOW;
            case "blue" -> CardColor.BLUE;
            case "green" -> CardColor.GREEN;
            case "none" -> CardColor.NONE;
            default -> throw new SnapshotException(Reason.CORRUPTED, "Unknown color key: " + key);
        };
    }
}
