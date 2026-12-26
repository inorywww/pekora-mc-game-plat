package dev.gameplat.engine.control;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntPredicate;

/** 每局一个，仅由服务端串行驱动。没有自己的倒计时，也不在存档中保留可执行的旧动作。 */
public final class SeatControls<I, A> {
    /** 仅会话能构造本席输入、核实绑定并通过正常规则入口执行意图。 */
    public interface Port<I, A> {
        Optional<UUID> participant(int seat);
        Optional<TurnWindow> window(int seat, UUID participant);
        Optional<I> input(int seat, UUID participant);
        boolean submit(int seat, UUID participant, long number, A intent);
    }

    private static final class Assignment<I, A> {
        final SeatControl control;
        final Function<I, A> strategy;
        long attempted = -1;

        Assignment(SeatControl control, Function<I, A> strategy) {
            this.control = control;
            this.strategy = strategy;
        }
    }

    private final UUID tableId;
    private final UUID roundId;
    private final Port<I, A> port;
    private final Map<Integer, Assignment<I, A>> computers = new LinkedHashMap<>();
    private final Map<Integer, SeatControl> finalDrivers = new LinkedHashMap<>();
    private boolean running;
    private boolean closed;

    public SeatControls(UUID tableId, UUID roundId, Port<I, A> port) {
        this.tableId = Objects.requireNonNull(tableId);
        this.roundId = Objects.requireNonNull(roundId);
        this.port = Objects.requireNonNull(port);
    }

    /** 默认沿用原真人绑定。切换操作来源不修改座次、参赛身份和牌区。 */
    public Optional<SeatControl> current(int seat) {
        var bound = port.participant(seat);
        var assigned = computers.get(seat);
        var driver = assigned == null ? finalDrivers.get(seat) : assigned.control;
        if (driver != null && bound.filter(driver.participant()::equals).isPresent()) return Optional.of(driver);
        return bound.map(SeatControl::player);
    }

    public boolean allowsPlayer(int seat, UUID participant) {
        return current(seat).filter(c -> c.driver() == SeatControl.Driver.PLAYER
                && c.participant().equals(participant)).isPresent();
    }

    public boolean assign(int seat, SeatControl control, Function<I, A> strategy) {
        if (closed || control.driver() != SeatControl.Driver.COMPUTER
                || port.participant(seat).filter(control.participant()::equals).isEmpty()) return false;
        computers.put(seat, new Assignment<>(control, Objects.requireNonNull(strategy)));
        return true;
    }

    public void revoke(int seat) {
        computers.remove(seat);
    }

    public boolean closed() {
        return closed;
    }

    /** 终局展示期间原玩家仍可实际归座、恢复暂停，但绝不能重开已关闭的决策窗口。 */
    public void returnToPlayer(int seat, UUID player) {
        if (port.participant(seat).filter(player::equals).isEmpty()) return;
        revoke(seat);
        finalDrivers.remove(seat);
    }

    public void close() {
        if (closed) return;
        closed = true;
        // 结算展示仍会投影视图。释放策略后保留最终归属，不能把私牌权限交还同名连接。
        computers.forEach((seat, assignment) -> finalDrivers.put(seat, assignment.control));
        computers.clear();
    }

    /** 每席单独核对，三席同时加倍时不能让一个人的选择占掉整桌窗口。 */
    public boolean tick(UUID table, UUID round) {
        return tick(table, round, seat -> true);
    }

    public boolean tick(UUID table, UUID round, IntPredicate available) {
        if (closed || running || computers.isEmpty() || !tableId.equals(table) || !roundId.equals(round)) return false;
        running = true;
        try {
            boolean changed = false;
            for (int seat : List.copyOf(computers.keySet())) {
                var assigned = computers.get(seat);
                if (assigned != null && available.test(seat)) changed |= act(seat, assigned, available);
            }
            return changed;
        } finally {
            running = false;
        }
    }

    private boolean act(int seat, Assignment<I, A> assigned, IntPredicate available) {
        UUID participant = assigned.control.participant();
        if (port.participant(seat).filter(participant::equals).isEmpty()) {
            revoke(seat);
            return false;
        }
        var window = port.window(seat, participant).orElse(null);
        if (window == null || !window.ready() || assigned.attempted == window.number()) return false;
        // 等待期间只读时钟，在真正要行动的那一刻才构造私牌和合法选项。
        var input = port.input(seat, participant);
        if (input.isEmpty()) return false;
        assigned.attempted = window.number();
        A intent = assigned.strategy.apply(input.get());
        // 计算期间可能已过期、归座、换人或拆桌。即使同一身份重新接手，旧意图也不能沿用。
        if (intent == null || computers.get(seat) != assigned || !available.test(seat)
                || port.participant(seat).filter(participant::equals).isEmpty()) return false;
        var live = port.window(seat, participant).orElse(null);
        return live != null && live.number() == window.number() && live.ready()
                && port.submit(seat, participant, window.number(), intent);
    }
}
