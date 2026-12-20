package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.save.SnapshotException;

import java.util.function.BooleanSupplier;
import java.util.function.IntPredicate;

/** 回合编号只在进入下一席时推进，同席选色和反转奖励不另开回合。 */
final class TurnOrder {
    record Turn(long number, int seat, boolean skipped) {}

    private final RoundSeats seats;
    private Turn current;
    private boolean clockwise = true;
    private boolean bonus;

    TurnOrder(RoundSeats seats, int firstSeat) {
        this.seats = seats;
        current = new Turn(1, firstSeat, false);
    }

    static TurnOrder restore(RoundSeats seats, long turnNumber, int actingSeat, boolean skipped,
                             boolean clockwise, boolean bonus) throws SnapshotException {
        if (turnNumber < 1 || !seats.contains(actingSeat)) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Invalid turn state: turn=" + turnNumber + " seat=" + actingSeat);
        }
        if (bonus && seats.clockwise().size() != 2) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Bonus turn only valid for 2 players");
        }
        TurnOrder order = new TurnOrder(seats, actingSeat);
        order.current = new Turn(turnNumber, actingSeat, skipped);
        order.clockwise = clockwise;
        order.bonus = bonus;
        return order;
    }

    Turn current() {
        return current;
    }

    boolean clockwise() {
        return clockwise;
    }

    boolean bonus() {
        return bonus;
    }

    void reverse() {
        clockwise = !clockwise;
    }

    boolean grantBonus() {
        if (seats.clockwise().size() != 2 || bonus) return false;
        bonus = true;
        return true;
    }

    // 只统计本次自动推进中确实无操作的席位。任何玩家决策（包括放弃、超时）
    // 都会结束本次扫描，下一次从零开始；跳过牌也不能作为僵局证据。
    boolean seekDecision(BooleanSupplier mustRespond, IntPredicate canAct, Runnable onTurnStart) {
        int blocked = 0;
        while (!mustRespond.getAsBoolean()) {
            if (!current.skipped()) {
                if (canAct.test(current.seat())) return true;
                if (++blocked == seats.clockwise().size()) return false;
            }
            advance(false);
            onTurnStart.run();
        }
        return true;
    }

    int nextSeat() {
        return seats.next(current.seat(), clockwise);
    }

    int previousSeat() {
        return seats.next(current.seat(), !clockwise);
    }

    Turn advance(boolean skipped) {
        bonus = false;
        int next = nextSeat();
        current = new Turn(current.number() + 1, next, skipped);
        return current;
    }
}
