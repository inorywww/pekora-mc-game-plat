package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.ManageCaps;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** 四色牌下行同步包。空快照用于清除客户端缓存并关闭对局界面。 */
public record ColorCardsUpdate(Optional<ColorCardsSnapshot> snapshot, Panel panel, Optional<SpectatorResult> result) {
    public ColorCardsUpdate(Optional<ColorCardsSnapshot> snapshot, Panel panel) {
        this(snapshot, panel, Optional.empty());
    }

    public ColorCardsUpdate {
        if (result.isPresent() && (snapshot.isPresent() || panel != Panel.CLOSE)) {
            throw new IllegalArgumentException("Spectator result must end the subscription");
        }
        snapshot.ifPresent(WheelCodec::validate);
    }

    private enum Payload { CLEAR, VIEW, RESULT }

    public enum Panel { KEEP, OPEN, CLOSE }

    private static final int MAX_SEATS = 4;
    private static final int MAX_CARDS = StandardDeck.SIZE;
    private static final int MAX_COLORS = 4;

    public void encode(FriendlyByteBuf out) {
        out.writeEnum(snapshot.isPresent() ? Payload.VIEW : result.isPresent() ? Payload.RESULT : Payload.CLEAR);
        if (snapshot.isEmpty()) {
            result.ifPresent(value -> value.encode(out));
            return;
        }
        out.writeEnum(panel);
        var view = snapshot.get();
        out.writeResourceLocation(view.dimension());
        out.writeBlockPos(view.center());
        out.writeUUID(view.tableId());
        out.writeUUID(view.roundId());

        out.writeVarInt(view.seats().size());
        for (var seat : view.seats()) {
            out.writeVarInt(seat.seat());
            out.writeBoolean(seat.playerId().isPresent());
            seat.playerId().ifPresent(out::writeUUID);
            out.writeUtf(seat.name(), 64);
            out.writeVarInt(seat.remaining());
            out.writeEnum(seat.status());
            out.writeBoolean(seat.maid());
        }

        out.writeBoolean(view.table().isPresent());
        if (view.table().isPresent()) {
            Table t = view.table().get();
            writeCard(out, t.top());
            out.writeEnum(t.colors().current());
            out.writeEnum(t.colors().lightning());
            out.writeVarInt(t.stockSize());
            out.writeVarInt(t.actingSeat());
            out.writeBoolean(t.clockwise());
            out.writeVarInt(t.penalty());
            out.writeVarInt(t.lightningPower());
            out.writeBoolean(t.lightningHit());
            out.writeVarLong(Math.max(0L, t.remainingMillis()));
            out.writeBoolean(t.paused());
            out.writeVarLong(t.timer().windowId());
            out.writeVarLong(t.timer().durationMillis());
            if (t.top().kind() == CardKind.WHEEL) {
                WheelCodec.write(out, t.wheel(), view.seats().stream().map(SeatEntry::seat).toList());
            }
        }

        // 仅当接收者是当前对局在座参与者时才编码私牌与合法操作。
        out.writeBoolean(view.personal().isPresent());
        if (view.personal().isPresent()) {
            Personal p = view.personal().get();
            out.writeVarInt(p.seat());
            writeCards(out, p.hand());
            out.writeBoolean(p.decision().isPresent());
            if (p.decision().isPresent()) {
                Decision d = p.decision().get();
                out.writeUUID(d.token().roundId());
                out.writeVarLong(d.token().number());
                out.writeVarInt(d.token().seat());
                out.writeVarInt(d.actions().size());
                for (Action action : d.actions()) {
                    out.writeEnum(action);
                }
                writeCards(out, d.playable());
                out.writeBoolean(d.combinationsAllowed());
                out.writeVarInt(d.colorChoices().size());
                for (CardColor color : d.colorChoices()) {
                    out.writeEnum(color);
                }
            }
        }

        out.writeBoolean(view.settlement().isPresent());
        if (view.settlement().isPresent()) {
            Settlement s = view.settlement().get();
            out.writeUUID(s.roundId());
            out.writeVarInt(s.entries().size());
            for (var entry : s.entries()) {
                out.writeVarInt(entry.seat());
                out.writeBoolean(entry.player() != null);
                if (entry.player() != null) out.writeUUID(entry.player());
                out.writeEnum(entry.outcome());
                out.writeVarInt(entry.remaining());
            }
        }

        out.writeVarLong(view.announceSeq());
        out.writeBoolean(view.announcedPlayer().isPresent());
        view.announcedPlayer().ifPresent(out::writeUUID);

        ManageCaps caps = view.manage();
        out.writeLong(caps.revision());
        out.writeBoolean(caps.canResume());
        out.writeBoolean(caps.needsMaidReplacement());
        out.writeBoolean(caps.canYield());
        out.writeBoolean(caps.canClear());
        out.writeVarInt(caps.takeoverSeats().size());
        for (int s : caps.takeoverSeats()) {
            out.writeVarInt(s);
        }
    }

    public static ColorCardsUpdate decode(FriendlyByteBuf in) {
        var payload = in.readEnum(Payload.class);
        if (payload == Payload.CLEAR) return new ColorCardsUpdate(Optional.empty(), Panel.CLOSE);
        if (payload == Payload.RESULT) {
            return new ColorCardsUpdate(Optional.empty(), Panel.CLOSE, Optional.of(SpectatorResult.decode(in)));
        }
        Panel panel = in.readEnum(Panel.class);
        var dimension = in.readResourceLocation();
        var center = in.readBlockPos();
        var tableId = in.readUUID();
        var roundId = in.readUUID();

        int seatCount = checkRange(in.readVarInt(), 2, MAX_SEATS, "seatCount");
        var seats = new ArrayList<SeatEntry>(seatCount);
        for (int i = 0; i < seatCount; i++) {
            int seatId = in.readVarInt();
            Optional<UUID> playerId = in.readBoolean() ? Optional.of(in.readUUID()) : Optional.empty();
            String name = in.readUtf(64);
            int remaining = checkRange(in.readVarInt(), 0, MAX_CARDS, "remaining");
            SeatStatus status = in.readEnum(SeatStatus.class);
            seats.add(new SeatEntry(seatId, playerId, name, remaining, status, in.readBoolean()));
        }

        Optional<Table> table = Optional.empty();
        if (in.readBoolean()) {
            Card top = readCard(in);
            TableColors colors = new TableColors(in.readEnum(CardColor.class), in.readEnum(CardColor.class));
            int stockSize = checkRange(in.readVarInt(), 0, MAX_CARDS - 1, "stockSize");
            int actingSeat = in.readVarInt();
            boolean clockwise = in.readBoolean();
            int penalty = checkRange(in.readVarInt(), 0, 12, "penalty");
            int lightningPower = checkRange(in.readVarInt(), 0, 8, "lightningPower");
            boolean lightningHit = in.readBoolean();
            long remainingMillis = in.readVarLong();
            boolean paused = in.readBoolean();
            var timer = new PublicTimer(in.readVarLong(), in.readVarLong());
            if (remainingMillis < 0 || remainingMillis > timer.durationMillis()) {
                throw new IllegalArgumentException("Invalid remaining time");
            }
            table = Optional.of(new Table(top, colors, stockSize, actingSeat, clockwise, penalty,
                    lightningPower, lightningHit, remainingMillis, paused, timer,
                    top.kind() == CardKind.WHEEL ? WheelCodec.read(in, seats.stream().map(SeatEntry::seat).toList())
                            : Optional.empty()));
        }

        Optional<Personal> personal = Optional.empty();
        if (in.readBoolean()) {
            int seat = in.readVarInt();
            List<Card> hand = readCards(in);
            Optional<Decision> decision = Optional.empty();
            if (in.readBoolean()) {
                Token token = new Token(in.readUUID(), in.readVarLong(), in.readVarInt());
                int actionCount = checkRange(in.readVarInt(), 0, Action.values().length, "actionCount");
                Set<Action> actions = EnumSet.noneOf(Action.class);
                for (int i = 0; i < actionCount; i++) actions.add(in.readEnum(Action.class));
                List<Card> playable = readCards(in);
                boolean combinations = in.readBoolean();
                int colorCount = checkRange(in.readVarInt(), 0, MAX_COLORS, "colorCount");
                List<CardColor> colors = new ArrayList<>(colorCount);
                for (int i = 0; i < colorCount; i++) colors.add(in.readEnum(CardColor.class));
                decision = Optional.of(new Decision(token, actions, playable, combinations, colors));
            }
            personal = Optional.of(new Personal(seat, hand, decision));
        }

        Optional<Settlement> settlement = Optional.empty();
        if (in.readBoolean()) {
            UUID settledRound = in.readUUID();
            int entryCount = checkRange(in.readVarInt(), 2, MAX_SEATS, "settlementCount");
            var entries = new ArrayList<Settlement.Entry>(entryCount);
            for (int i = 0; i < entryCount; i++) {
                int seat = in.readVarInt();
                UUID player = in.readBoolean() ? in.readUUID() : null;
                entries.add(new Settlement.Entry(seat, player,
                        in.readEnum(Settlement.Outcome.class),
                        checkRange(in.readVarInt(), 0, MAX_CARDS, "settledRemaining")));
            }
            settlement = Optional.of(new Settlement(settledRound, entries));
        }

        long announceSeq = in.readVarLong();
        Optional<UUID> announcedPlayer = in.readBoolean() ? Optional.of(in.readUUID()) : Optional.empty();

        long revision = in.readLong();
        boolean canResume = in.readBoolean();
        boolean replaceMaid = in.readBoolean();
        boolean canYield = in.readBoolean();
        boolean canClear = in.readBoolean();
        int takeoverCount = checkRange(in.readVarInt(), 0, MAX_SEATS, "takeoverCount");
        var takeoverSeats = new ArrayList<Integer>(takeoverCount);
        for (int i = 0; i < takeoverCount; i++) {
            takeoverSeats.add(in.readVarInt());
        }
        var manage = new ManageCaps(canResume, canYield, canClear, takeoverSeats, revision, replaceMaid);

        return new ColorCardsUpdate(Optional.of(new ColorCardsSnapshot(dimension, center, tableId, roundId,
                seats, table, personal, settlement, announceSeq, announcedPlayer, manage)), panel);
    }

    private static void writeCards(FriendlyByteBuf out, List<Card> cards) {
        out.writeVarInt(cards.size());
        for (Card card : cards) writeCard(out, card);
    }

    private static List<Card> readCards(FriendlyByteBuf in) {
        int count = checkRange(in.readVarInt(), 0, MAX_CARDS, "cardCount");
        List<Card> cards = new ArrayList<>(count);
        for (int i = 0; i < count; i++) cards.add(readCard(in));
        return cards;
    }

    private static void writeCard(FriendlyByteBuf out, Card card) {
        out.writeEnum(card.color());
        out.writeEnum(card.kind());
        out.writeByte(card.number());
        out.writeByte(card.copy());
    }

    private static Card readCard(FriendlyByteBuf in) {
        return new Card(in.readEnum(CardColor.class), in.readEnum(CardKind.class), in.readByte(), in.readByte());
    }

    private static int checkRange(int value, int min, int max, String field) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(field + " out of range: " + value);
        }
        return value;
    }
}
