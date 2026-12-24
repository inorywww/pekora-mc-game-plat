package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.save.SnapshotException;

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

    void skipOpening() {
        current = new Turn(current.number(), current.seat(), true);
    }

    // 跨 tick 保留连续无牌可走的席位数。跳过、摸牌和玩家决策均不能当作僵局证据。
    int blockedCount(int previous, boolean canAct) {
        return current.skipped() || canAct ? 0 : previous + 1;
    }

    boolean allBlocked(int count) {
        return count == seats.clockwise().size();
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
