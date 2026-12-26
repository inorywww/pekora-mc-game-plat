package dev.gameplat.common.game;

import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.control.SeatControl.ComputerRole;
import dev.gameplat.engine.games.colorcards.Presence;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;

/** 每局按逻辑席和当前绑定的真人累计实际运行时间。托管不改变在座状态或开局阵容。 */
public final class DisconnectTracker {
    static final int DELAY_MILLIS = 5_000;
    record State(UUID player, int elapsed, boolean managed) {}

    private final LongSupplier clock;
    private final Map<Integer, State> states = new HashMap<>();
    private long last;
    private boolean running;
    // 脱离世界的规则测试默认都有实椅。挂入世界时由牌桌先核对，读档不沿用旧掩码。
    private int chairs = -1;

    public DisconnectTracker(LongSupplier clock) {
        this.clock = clock;
        last = clock.getAsLong();
    }

    public boolean isManaged(int seat) {
        var state = states.get(seat);
        return state != null && state.managed();
    }

    public boolean needsChairs() {
        return !states.isEmpty();
    }

    public void updateChairs(int mask) {
        chairs = mask;
    }

    boolean hasChair(SeatSession session, int seat) {
        return (chairs & (1 << session.chairOfSeat(seat).orElseThrow())) != 0;
    }

    public boolean missingChair(SeatSession session) {
        for (int seat : states.keySet()) {
            if (!hasChair(session, seat)) return true;
        }
        return false;
    }

    private void advance() {
        long now = clock.getAsLong();
        if (now <= last) return;
        long delta = now - last;
        last = now;
        if (!running || states.isEmpty()) return;
        states.replaceAll((seat, state) -> state.elapsed() == DELAY_MILLIS ? state :
                new State(state.player(), (int) Math.min(DELAY_MILLIS, state.elapsed() + delta), false));
    }

    /** 先按上一个暂停状态结清时间，再处理新绑定。重连可中断等待，已托管则要实际归座。 */
    public void reconcile(SeatSession session) {
        advance();
        running = !session.paused();
        for (int seat : session.seatIds()) {
            if (session.computers().isComputer(seat)) continue;
            var previous = states.get(seat);
            var presence = session.presence(seat).orElse(null);
            if (previous == null && presence != Presence.OFFLINE) continue;
            var player = session.controls().current(seat).map(SeatControl::participant).orElse(null);
            if (previous != null && (!previous.player().equals(player) || presence == Presence.SEATED
                    || presence == Presence.AWAY && previous.elapsed() < DELAY_MILLIS)) {
                states.remove(seat);
                if (previous.managed()) {
                    session.controls().returnToPlayer(seat, previous.player());
                    session.managedChanged(seat, false);
                }
            }
            if (player != null && presence == Presence.OFFLINE && !session.controls().closed()) {
                states.putIfAbsent(seat, new State(player, 0, false));
            }
        }
    }

    boolean tick(SeatSession session) {
        if (!running || states.isEmpty() || session.controls().closed()) return false;
        advance();
        boolean changed = false;
        for (var entry : states.entrySet()) {
            int seat = entry.getKey();
            var state = entry.getValue();
            if (state.managed() || state.elapsed() < DELAY_MILLIS || !hasChair(session, seat)) continue;
            changed |= bind(session, seat, state.player());
        }
        return changed;
    }

    private boolean bind(SeatSession session, int seat, UUID player) {
        if (!session.assignComputer(seat, SeatControl.computer(player), ComputerRole.DISCONNECTED_PLAYER,
                ThreadLocalRandom.current().nextLong())) return false;
        states.put(seat, new State(player, DELAY_MILLIS, true));
        session.managedChanged(seat, true);
        return true;
    }

    Map<Integer, State> snapshot() {
        advance();
        return Map.copyOf(states);
    }

    boolean restore(SeatSession session, int seat, State saved) {
        var current = states.get(seat);
        if (current == null || !current.player().equals(saved.player())) return false;
        if (saved.managed()) return bind(session, seat, saved.player());
        states.put(seat, saved);
        return true;
    }
}
