package dev.gameplat.common.game.texasholdem.network;

import dev.gameplat.engine.games.texasholdem.HandResult;
import net.minecraft.network.FriendlyByteBuf;

/** 本手已确认的公开动作。at 相对当前展示起点，换段时平移，暂停时不变。 */
public record HoldemAction(long id, int at, int seat, Kind kind, int amount, int paid, Source source) {
    public enum Kind {
        SMALL_BLIND, BIG_BLIND, CHECK, CALL, BET, RAISE, FOLD, ALL_IN, ALL_IN_CALL, REFUND, FLOP, TURN, RIVER
    }
    public enum Source { PLAYER, COMPUTER, MANAGED, TIMEOUT, SYSTEM }

    public HoldemAction {
        boolean card = kind == Kind.FLOP || kind == Kind.TURN || kind == Kind.RIVER;
        boolean neutral = card || kind == Kind.CHECK || kind == Kind.FOLD;
        boolean automatic = card || kind == Kind.REFUND || kind == Kind.SMALL_BLIND || kind == Kind.BIG_BLIND;
        if (id <= 0 || at > 12_000 || at > 0 && !automatic
                || kind == null || source == null || (card ? seat != -1 : seat < 0)
                || amount < 0 || amount > 8000 || paid < 0 || paid > amount || (amount == 0) != neutral
                || (paid == 0) != (neutral || kind == Kind.REFUND)
                || automatic != (source == Source.SYSTEM)
                || (source == Source.TIMEOUT || source == Source.MANAGED) && !neutral) {
            throw new IllegalArgumentException("Invalid public action");
        }
    }

    public boolean allIn() { return kind == Kind.ALL_IN || kind == Kind.ALL_IN_CALL; }

    public int duration() {
        return switch (kind) {
            case SMALL_BLIND, BIG_BLIND -> 720;
            case CHECK -> 1080;
            case CALL -> 1000;
            case BET -> 1100;
            case RAISE -> 1300;
            case FOLD -> 1200;
            case ALL_IN, ALL_IN_CALL -> 1840;
            case REFUND -> HandResult.REFUND_MILLIS;
            default -> 0;
        };
    }

    public HoldemAction earlier(int elapsed) {
        return new HoldemAction(id, (int) Math.max(-60_000L, (long) at - elapsed), seat, kind, amount, paid, source);
    }

    static void write(FriendlyByteBuf out, HoldemAction row) {
        out.writeVarLong(row.id);
        out.writeVarInt(row.at);
        out.writeVarInt(row.seat);
        out.writeEnum(row.kind);
        out.writeVarInt(row.amount);
        out.writeVarInt(row.paid);
        out.writeEnum(row.source);
    }

    static HoldemAction read(FriendlyByteBuf in) {
        return new HoldemAction(in.readVarLong(), in.readVarInt(), in.readVarInt(), in.readEnum(Kind.class),
                in.readVarInt(), in.readVarInt(), in.readEnum(Source.class));
    }
}
