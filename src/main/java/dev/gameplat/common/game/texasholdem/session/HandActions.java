package dev.gameplat.common.game.texasholdem.session;

import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemAction.Kind;
import dev.gameplat.common.game.texasholdem.network.HoldemAction.Source;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;

import java.util.ArrayList;
import java.util.List;

/** 保留本手最后四个可见动作，不记底牌或牌序。换段时平移旧事件，避免重播。 */
final class HandActions {
    private final List<HoldemAction> rows = new ArrayList<>(4);

    List<HoldemAction> rows() { return List.copyOf(rows); }

    void restore(List<HoldemAction> recent) {
        rows.clear();
        rows.addAll(recent);
    }

    void deal(HoldemView view, HoldemMotion motion) {
        rows.clear();
        blind(view, motion, view.smallBlind(), Kind.SMALL_BLIND, 240);
        blind(view, motion, view.bigBlind(), Kind.BIG_BLIND, 480);
    }

    private void blind(HoldemView view, HoldemMotion motion, int id, Kind kind, int at) {
        var seat = view.seats().stream().filter(s -> s.seatId() == id).findFirst().orElseThrow();
        int paid = seat.paidThisRound() + (id == motion.refundSeat() ? motion.refundAmount() : 0);
        add(at, id, kind, paid, paid, Source.SYSTEM);
    }

    void advance(int elapsed, BetDecision decision, BetDecision.Action action, long target, Source source) {
        rows.replaceAll(row -> row.earlier(elapsed));
        if (decision == null) return;
        var a = decision.amounts();
        Kind kind = switch (action) {
            case ALL_IN -> target <= a.toMatch() ? Kind.ALL_IN_CALL : Kind.ALL_IN;
            case RAISE -> Kind.RAISE;
            case BET -> Kind.BET;
            case FOLD -> Kind.FOLD;
            case CALL -> Kind.CALL;
            case CHECK -> Kind.CHECK;
        };
        int paid = switch (action) {
            case CHECK, FOLD -> 0;
            case CALL -> a.callCost();
            default -> Math.toIntExact(target) - a.paid();
        };
        int amount = kind == Kind.RAISE || kind == Kind.ALL_IN ? Math.toIntExact(target) : paid;
        add(0, decision.seat(), kind, amount, paid, source);
    }

    void refund(HoldemMotion motion, int at) {
        add(at, motion.refundSeat(), Kind.REFUND, motion.refundAmount(), 0, Source.SYSTEM);
    }

    void flip(int size, int at) {
        var kind = switch (size) {
            case 3 -> Kind.FLOP;
            case 4 -> Kind.TURN;
            case 5 -> Kind.RIVER;
            default -> throw new IllegalArgumentException("Unknown board");
        };
        add(at, -1, kind, 0, 0, Source.SYSTEM);
    }

    private void add(int at, int seat, Kind kind, int amount, int paid, Source source) {
        long id = rows.isEmpty() ? 1 : rows.get(rows.size() - 1).id() + 1;
        if (rows.size() == 4) rows.remove(0);
        rows.add(new HoldemAction(id, at, seat, kind, amount, paid, source));
    }
}
