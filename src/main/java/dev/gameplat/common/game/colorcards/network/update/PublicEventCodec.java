package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect.*;
import dev.gameplat.engine.games.colorcards.event.LightningEffect.*;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;
import net.minecraft.network.FriendlyByteBuf;

import java.util.List;
import java.util.OptionalInt;

/** 公开事件只使用定长数字字段，席位按同包快照中的手牌行索引引用。 */
final class PublicEventCodec {
    private final FriendlyByteBuf buf;
    private final List<Hand> hands;

    PublicEventCodec(FriendlyByteBuf buf, List<Hand> hands) {
        this.buf = buf;
        this.hands = hands;
    }

    void write(Event event) {
        if (event instanceof Played e) {
            buf.writeByte(0).writeByte(index(e.seat())).writeByte(e.color().ordinal())
                    .writeByte(e.kind().ordinal()).writeByte(e.number());
        } else if (event instanceof Drew e) {
            buf.writeByte(1).writeByte(index(e.seat())).writeByte(count(e.count(), 12));
        } else if (event instanceof Recycled e) {
            buf.writeByte(2).writeByte(count(e.count(), StandardDeck.SIZE - 1));
        } else if (event instanceof Cleared e) {
            buf.writeByte(3).writeByte(index(e.seat())).writeByte(count(e.totalRemoved(), 21));
        } else if (event instanceof AnnouncedOne e) {
            buf.writeByte(4).writeByte(index(e.seat()));
        } else if (event instanceof ColorChosen e) {
            buf.writeByte(5).writeByte(index(e.seat())).writeByte(e.color().ordinal());
        } else if (event instanceof Reversed e) {
            buf.writeByte(6).writeByte(index(e.source())).writeByte(index(e.target()))
                    .writeBoolean(e.clockwise()).writeBoolean(e.defense());
        } else if (event instanceof BonusGranted e) {
            buf.writeByte(7).writeByte(index(e.seat()));
        } else if (event instanceof Skipped e) {
            buf.writeByte(8).writeByte(index(e.source())).writeByte(index(e.target()));
        } else if (event instanceof PenaltySent e) {
            buf.writeByte(9).writeByte(index(e.source())).writeByte(index(e.target()))
                    .writeByte(e.via().ordinal()).writeByte(e.amount());
        } else if (event instanceof PenaltyAccepted e) {
            buf.writeByte(10).writeByte(index(e.seat())).writeByte(e.amount());
        } else if (event instanceof Shielded e) {
            buf.writeByte(11).writeByte(index(e.seat())).writeByte(e.use().ordinal());
        } else if (event instanceof Passed e) {
            buf.writeByte(12).writeByte(index(e.source())).writeByte(index(e.target()))
                    .writeBoolean(e.clockwise()).writeByte(e.power());
        } else if (event instanceof Checked e) {
            buf.writeByte(13).writeByte(index(e.seat())).writeByte(e.targetColor().ordinal())
                    .writeByte(e.rolledColor().ordinal()).writeByte(e.powerAfter());
        } else if (event instanceof Accepted e) {
            buf.writeByte(14).writeByte(index(e.seat())).writeByte(e.power());
        } else if (event instanceof RoundEnded e) {
            buf.writeByte(15).writeBoolean(e.winner().isPresent());
            e.winner().ifPresent(seat -> buf.writeByte(index(seat)));
        } else if (event instanceof TurnPassed e) {
            buf.writeByte(16).writeByte(index(e.seat())).writeBoolean(e.bonus());
        } else if (event instanceof WheelStarted e) {
            buf.writeByte(17).writeByte(index(e.source())).writeByte(index(e.target()));
        } else if (event instanceof WheelStopped e) {
            buf.writeByte(18).writeByte(index(e.target())).writeByte(e.sector());
        } else {
            throw new IllegalArgumentException("Unknown public event");
        }
    }

    Event read() {
        return switch (buf.readUnsignedByte()) {
            case 0 -> new Played(seat(), value(CardColor.values()), value(CardKind.values()), buf.readByte());
            case 1 -> new Drew(seat(), count(buf.readUnsignedByte(), 12));
            case 2 -> new Recycled(count(buf.readUnsignedByte(), StandardDeck.SIZE - 1));
            case 3 -> new Cleared(seat(), count(buf.readUnsignedByte(), 21));
            case 4 -> new AnnouncedOne(seat());
            case 5 -> new ColorChosen(seat(), value(CardColor.values()));
            case 6 -> new Reversed(seat(), seat(), flag(), flag());
            case 7 -> new BonusGranted(seat());
            case 8 -> new Skipped(seat(), seat());
            case 9 -> new PenaltySent(seat(), seat(), value(CardKind.values()), buf.readUnsignedByte());
            case 10 -> new PenaltyAccepted(seat(), buf.readUnsignedByte());
            case 11 -> new Shielded(seat(), value(ShieldUse.values()));
            case 12 -> new Passed(seat(), seat(), flag(), buf.readUnsignedByte());
            case 13 -> new Checked(seat(), value(CardColor.values()), value(CardColor.values()), buf.readUnsignedByte());
            case 14 -> new Accepted(seat(), buf.readUnsignedByte());
            case 15 -> new RoundEnded(flag() ? OptionalInt.of(seat()) : OptionalInt.empty());
            case 16 -> new TurnPassed(seat(), flag());
            case 17 -> new WheelStarted(seat(), seat());
            case 18 -> new WheelStopped(seat(), buf.readUnsignedByte());
            default -> throw new IllegalArgumentException("Unknown public event tag");
        };
    }

    private int index(int seat) {
        for (int i = 0; i < hands.size(); i++) {
            if (hands.get(i).seat() == seat) return i;
        }
        throw new IllegalArgumentException("Event references absent seat");
    }

    private int seat() {
        int index = buf.readUnsignedByte();
        if (index >= hands.size()) throw new IllegalArgumentException("Invalid event seat index");
        return hands.get(index).seat();
    }

    private boolean flag() {
        int flag = buf.readUnsignedByte();
        if (flag > 1) throw new IllegalArgumentException("Invalid event flag");
        return flag == 1;
    }

    private <T> T value(T[] values) {
        int index = buf.readUnsignedByte();
        if (index >= values.length) throw new IllegalArgumentException("Invalid event enum");
        return values[index];
    }

    private static int count(int count, int max) {
        if (count < 1 || count > max) throw new IllegalArgumentException("Invalid event card count");
        return count;
    }
}
