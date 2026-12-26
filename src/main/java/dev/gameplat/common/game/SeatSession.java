package dev.gameplat.common.game;

import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.control.SeatControl.ComputerRole;
import dev.gameplat.engine.control.SeatControls;
import dev.gameplat.engine.games.colorcards.Presence;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;

/** 牌桌只处理真实乘坐和在线状态。手牌、动作与结算由各自的游戏会话管理。 */
public interface SeatSession {
    LongSupplier MILLIS = () -> System.nanoTime() / 1_000_000L;

    UUID tableId();
    UUID roundId();
    SeatControls<?, ?> controls();
    ComputerRoster computers();
    DisconnectTracker disconnects();
    Set<Integer> seatIds();
    Optional<Presence> presence(int seat);
    boolean paused();
    void managedChanged(int seat, boolean active);

    default boolean isManaged(int seat) {
        return disconnects().isManaged(seat);
    }
    /** 电脑的椅子缺失时保留身份，按暂离处理，手动恢复后仍可按原规则超时。 */
    boolean updateComputerPresence(int seat, boolean seated);

    /** 非真人身份由本局阵容确定。只有仍由真实女仆扮演的席位持有实体标识。 */
    static void bindComputers(SeatSession session, int seatCount) {
        var seats = session.computers().controlledSeats();
        if (seats.size() >= seatCount) throw new IllegalArgumentException("Missing human seat");
        for (int seat : seats) {
            var id = session.controls().current(seat)
                    .orElseThrow(() -> new IllegalArgumentException("Unbound computer seat")).participant();
            UUID entity = session.computers().maids().get(seat);
            if (entity != null && !entity.equals(id)) throw new IllegalArgumentException("Unexpected maid UUID");
            var control = new SeatControl(id, SeatControl.Driver.COMPUTER, Optional.ofNullable(entity));
            if (!session.assignComputer(seat, control, ComputerRole.REGULAR,
                    ThreadLocalRandom.current().nextLong())) {
                throw new IllegalArgumentException("Invalid computer assignment");
            }
        }
    }

    static Optional<ComputerRoster> replaceMaidDriver(SeatSession session, int seat, ComputerAppearance appearance) {
        var roster = session.computers();
        UUID id = roster.maids().get(seat);
        if (id == null || appearance == null || !session.isActive() || session.controls().closed()
                || roster.bySeat().containsValue(appearance)) return Optional.empty();
        if (!session.assignComputer(seat, SeatControl.computer(id), ComputerRole.REGULAR,
                ThreadLocalRandom.current().nextLong())) return Optional.empty();
        return Optional.of(roster.replaceMaid(seat, appearance));
    }

    boolean replaceMaid(int seat, ComputerAppearance appearance);
    void maidAvailabilityChanged();
    boolean resume(UUID player);

    default boolean needsMaidReplacement() {
        return paused() && !controls().closed() && computers().maids().keySet().stream()
                .anyMatch(seat -> presence(seat).orElse(null) != Presence.SEATED && disconnects().hasChair(this, seat));
    }

    /** 实椅缺失时只保留原席。替补最后一个空缺可能已触发到齐自动恢复。 */
    default boolean resumeWithMaidReplacement(UUID actor) {
        int own = seatOf(actor).orElse(-1);
        if (!needsMaidReplacement() || !controls().allowsPlayer(own, actor)
                || presence(own).orElse(null) != Presence.SEATED) return false;
        for (int seat : computers().maids().keySet()) {
            if (presence(seat).orElse(null) != Presence.SEATED && disconnects().hasChair(this, seat)
                    && !replaceMissingMaid(seat)) return false;
        }
        return !paused() || resume(actor);
    }

    default boolean replaceMissingMaid(int seat) {
        var pool = new java.util.ArrayList<>(java.util.List.of(ComputerAppearance.values()));
        pool.removeAll(computers().bySeat().values());
        return !pool.isEmpty() && replaceMaid(seat, pool.get(ThreadLocalRandom.current().nextInt(pool.size())));
    }

    /** 每席独立策略。调用方单独提供策略种子，不得复用发牌或效果的随机状态。 */
    boolean assignComputer(int seat, SeatControl control, ComputerRole role, long strategySeed);
    OptionalInt seatOf(UUID player);
    OptionalInt chairOfSeat(int seat);
    boolean updatePresence(UUID player, Presence presence);
    void markOnline(UUID player);
    boolean tick();
    boolean isActive();

    /** 世界刻先处理到期和展示，再检查各席。真人操作路径上的 tick() 不会递归调用电脑。 */
    default boolean serverTick() {
        boolean changed = tick();
        if (!isActive()) {
            controls().close();
            return changed;
        }
        if (paused()) return changed;
        // 同刻到期先走原超时。接手后只向仍有效且有实椅的席位索取新决定。
        changed |= disconnects().tick(this);
        return controls().tick(tableId(), roundId(), seat -> disconnects().hasChair(this, seat)) || changed;
    }
}
