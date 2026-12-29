package dev.gameplat.common.game.texasholdem.session;

import dev.gameplat.common.game.DisconnectTracker;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemAction.Source;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.engine.CardTiming;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.common.game.texasholdem.network.HoldemReady;
import dev.gameplat.common.game.texasholdem.network.HoldemTime;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.control.SeatControls;
import dev.gameplat.engine.control.SeatControl.ComputerRole;
import dev.gameplat.engine.control.SeatControl.Driver;
import dev.gameplat.engine.games.texasholdem.HoldemMatch;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.ResultFormat;
import dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy;
import dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy.Input;
import dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy.Intent;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** 真人席从开场至终局固定。归座只改变在场状态，不重新分配席位或手牌。 */
public final class HoldemSession implements SeatSession {
    private final UUID tableId;
    private final UUID roundId;
    private final List<Member> members;
    private Map<UUID, String> names;
    private ComputerRoster computers;
    private final Map<Integer, Presence> presence = new HashMap<>();
    private final Set<Integer> ready = new HashSet<>();
    private final SeatControls<Input, Intent> controls;
    private final DisconnectTracker disconnects;
    private final HoldemMatch match;
    private final HandPresentation presentation;
    private final LongSupplier clock;
    private final Runnable onSettled;
    private final Runnable onDirty;
    private Consumer<HoldemSession> onResult;
    private boolean notified;
    private long lastTick;
    private long token;
    private long revision = ThreadLocalRandom.current().nextLong();

    public static HoldemSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                      long seed, Runnable settled, Runnable dirty) {
        return start(tableId, members, names, ComputerRoster.EMPTY, seed, MILLIS, settled, dirty);
    }

    public static HoldemSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                      ComputerRoster computers, long seed, Runnable settled, Runnable dirty) {
        return start(tableId, members, names, computers, seed, MILLIS, settled, dirty);
    }

    public static HoldemSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                      ComputerRoster computers, long seed, LongSupplier clock,
                                      Runnable settled, Runnable dirty) {
        return new HoldemSession(tableId, UUID.randomUUID(), members, names, computers, seed, null, false, ResultFormat.CURRENT,
                clock, settled, dirty);
    }

    public static HoldemSession restore(UUID tableId, UUID roundId, List<Member> members, Map<UUID, String> names,
                                        HoldemSnapshot state, boolean notified, LongSupplier clock,
                                        Runnable settled, Runnable dirty) {
        return restore(tableId, roundId, members, names, ComputerRoster.EMPTY, state, notified, clock, settled, dirty);
    }

    public static HoldemSession restore(UUID tableId, UUID roundId, List<Member> members, Map<UUID, String> names,
                                        ComputerRoster computers, HoldemSnapshot state, boolean notified,
                                        LongSupplier clock, Runnable settled, Runnable dirty) {
        return new HoldemSession(tableId, roundId, members, names, computers, 0, Objects.requireNonNull(state),
                notified, ResultFormat.CURRENT, clock, settled, dirty);
    }

    /** 只有服务端阻塞的发牌、换轮和全下补牌需要重新定位展示。 */
    public static HoldemSession restore(UUID tableId, UUID roundId, List<Member> members, Map<UUID, String> names,
                                        ComputerRoster computers, HoldemSnapshot state, boolean notified,
                                        LongSupplier clock, Runnable settled, Runnable dirty,
                                        HoldemMotion motion, int elapsed) {
        var session = restore(tableId, roundId, members, names, computers, state, notified, clock, settled, dirty);
        session.presentation.restore(session.match, state, motion, elapsed);
        return session;
    }

    public static HoldemSession restoreResult(UUID tableId, UUID roundId, List<Member> members,
                                              Map<UUID, String> names, ComputerRoster computers,
                                              HoldemSnapshot state, boolean notified, LongSupplier clock,
                                              Runnable settled, Runnable dirty, int[] seats, ResultFormat format) {
        var session = new HoldemSession(tableId, roundId, members, names, computers, 0, state, notified,
                format, clock, settled, dirty);
        for (int seat : seats) {
            if (!session.match.readingResult() || computers.isComputer(seat)
                    || !session.presence.containsKey(seat) || !session.ready.add(seat)) {
                throw new IllegalArgumentException("Invalid ready seat");
            }
        }
        return session;
    }

    private HoldemSession(UUID tableId, UUID roundId, List<Member> members, Map<UUID, String> names,
                          ComputerRoster computers, long seed, HoldemSnapshot state, boolean notified, ResultFormat format,
                          LongSupplier clock, Runnable settled, Runnable dirty) {
        this.computers = Objects.requireNonNull(computers);
        this.tableId = Objects.requireNonNull(tableId);
        this.roundId = Objects.requireNonNull(roundId);
        this.members = List.copyOf(members);
        var labels = new HashMap<>(names);
        for (var member : this.members) {
            var appearance = computers.bySeat().get(member.seatId());
            if (appearance != null) labels.put(member.playerId(), appearance.publicName());
            else labels.putIfAbsent(member.playerId(), member.playerId().toString().substring(0, 8));
        }
        this.names = Map.copyOf(labels);
        if (this.names.values().stream().anyMatch(name -> name.length() > 64)
                || names.keySet().stream().anyMatch(player -> seatOf(player).isEmpty())) {
            throw new IllegalArgumentException("Invalid player name or binding");
        }
        this.clock = clock;
        onSettled = Objects.requireNonNull(settled);
        onDirty = Objects.requireNonNull(dirty);
        // 一次服务端事件中，读计时、检查超时、提交和保存始终看到同一刻。
        lastTick = clock.getAsLong();
        match = state == null ? new HoldemMatch(this.members, seed, () -> lastTick)
                : new HoldemMatch(this.members, state, () -> lastTick, format);
        if (notified && match.finalScore().isEmpty()) throw new IllegalArgumentException("Premature result");
        presentation = new HandPresentation(match, lastTick, state);
        // 桌档里的通知位只做一致性检查。账本可能尚未落盘，每次重载都按原 ID 重新核账。
        this.notified = false;
        renewToken();
        for (var m : members) {
            int seat = m.seatId();
            var initial = state == null || computers.bySeat().containsKey(seat) ? Presence.SEATED : Presence.OFFLINE;
            if (state != null && computers.maids().containsKey(seat)) initial = Presence.AWAY;
            presence.put(seat, initial);
        }
        controls = new SeatControls<>(tableId, roundId, new HoldemControlPort(this));
        SeatSession.bindComputers(this, members.size());
        if (match.finalScore().isPresent()) controls.close();
        disconnects = new DisconnectTracker(() -> lastTick);
        disconnects.reconcile(this);
    }

    public UUID tableId() { return tableId; }
    public UUID roundId() { return roundId; }
    public List<Member> members() { return members; }
    public Map<UUID, String> names() { return names; }
    public HoldemMatch match() { return match; }
    public HoldemMotion motion() { return presentation.motion(); }
    public void restoreRecent(List<HoldemAction> rows) {
        if (!paused() || rows.size() > 4 || rows.stream().anyMatch(a -> a.seat() >= 0 && !presence.containsKey(a.seat()))) {
            throw new IllegalArgumentException("Invalid recent actions");
        }
        presentation.restoreRecent(rows);
    }

    public HoldemTime time() { return new HoldemTime(presentation.elapsed(lastTick), (int) remaining()); }
    public HoldemTime publicTime() {
        return new HoldemTime(presentation.elapsed(lastTick), (int) decisionTime());
    }
    public long token() { return token; }
    public long revision() { return revision; }
    public boolean resultNotified() { return notified; }
    public boolean paused() { return match.paused(); }
    public boolean isActive() { return !match.finished() && (!controls.closed() || match.finalScore().isPresent()); }
    public SeatControls<Input, Intent> controls() { return controls; }
    public ComputerRoster computers() { return computers; }
    public DisconnectTracker disconnects() { return disconnects; }
    public Set<Integer> seatIds() { return Set.copyOf(presence.keySet()); }
    public Optional<Presence> presence(int seat) { return Optional.ofNullable(presence.get(seat)); }

    public OptionalInt seatOf(UUID player) {
        return members.stream().filter(m -> m.playerId().equals(player)).mapToInt(Member::seatId).findFirst();
    }

    public OptionalInt chairOfSeat(int seat) {
        return members.stream().filter(m -> m.seatId() == seat).mapToInt(Member::chairIndex).findFirst();
    }

    public void whenResultReady(Consumer<HoldemSession> handler) {
        if (notified) return;
        onResult = Objects.requireNonNull(handler);
        if (match.finalScore().isPresent()) {
            publishResult();
            onDirty.run();
        }
    }

    private void publishResult() {
        if (match.finalScore().isEmpty()) return;
        controls.close();
        if (onResult == null || notified) return;
        var handler = onResult;
        onResult = null;
        notified = true;
        handler.accept(this);
    }

    public boolean submit(UUID player, long expected, Action action, long target) {
        int seat = seatOf(player).orElse(-1);
        if (expected != token || !canSubmit(seat, player, Driver.PLAYER)) return false;
        return submit(seat, player, expected, action, target, Driver.PLAYER);
    }

    boolean canSubmit(int seat, UUID player, Driver driver) {
        if (paused() || controls.closed()) return false;
        if (presence.get(seat) != Presence.SEATED && !(driver == Driver.COMPUTER && isManaged(seat))) return false;
        return controls.current(seat).filter(c -> c.driver() == driver && c.participant().equals(player)).isPresent();
    }

    boolean submit(int seat, UUID player, long expected, Action action, long target, Driver driver) {
        if (action == null || match.decisionFor(seat).isEmpty()) return false;
        // 到期动作优先。策略计算和网络传输不能延长本席时限。
        tick();
        var decision = match.decisionFor(seat).orElse(null);
        if (decision == null || !canSubmit(seat, player, driver)
                || expected != (driver == Driver.PLAYER ? token : decision.id())) return false;
        if (isManaged(seat) && action != Action.CHECK && action != Action.FOLD) return false;
        if (!match.submit(seat, decision.id(), action, target)) return false;
        changed(decision, action, target, driver == Driver.PLAYER ? Source.PLAYER
                : isManaged(seat) ? Source.MANAGED : Source.COMPUTER);
        return true;
    }

    public Set<Integer> readySeats() { return Set.copyOf(ready); }

    private boolean seatedHuman(int seat) {
        return presence.get(seat) == Presence.SEATED && !computers.isComputer(seat);
    }

    public HoldemReady ready(int self) {
        return match.readingResult() && seatedHuman(self) ? countReady(self) : HoldemReady.NONE;
    }

    private HoldemReady countReady(int self) {
        int total = 0, count = 0;
        for (int seat : presence.keySet()) {
            if (!seatedHuman(seat)) continue;
            total++;
            if (ready.contains(seat)) count++;
        }
        return new HoldemReady(count, total, ready.contains(self));
    }

    public boolean ready(UUID player, long expected) {
        tick();
        int seat = seatOf(player).orElse(-1);
        if (expected != token || !match.readingResult() || !canSubmit(seat, player, Driver.PLAYER)
                || !ready.add(seat)) return false;
        // 同一把内不同真人可以并发准备，不能让第一人的点击使第二人的凭据失效。
        if (!advanceIfReady()) onDirty.run();
        return true;
    }

    private boolean advanceIfReady() {
        if (ready.isEmpty() || paused() || !match.readingResult()) return false;
        var summary = countReady(-1);
        if (summary.total() == 0 || summary.count() < summary.total()
                || !match.advanceReady(match.viewFor(null).handNumber())) return false;
        changed();
        return true;
    }

    public boolean tick() {
        if (!isActive() || paused()) return false;
        long before = remaining();
        boolean reading = match.readingResult();
        long previousTick = lastTick;
        lastTick = Math.max(lastTick, clock.getAsLong());
        boolean advanced;
        // 只在发牌或全下补牌时阻塞。普通推注与下一席并行，客户端不参与放行。
        if (presentation.publish(match.boardSize(), presentation.elapsed(lastTick))) onDirty.run();
        if (presentation.blocking(match, lastTick)) {
            if (lastTick != previousTick) onDirty.run();
            return false;
        }
        var expired = match.pendingTimeout();
        if (match.showingDeal()) {
            var view = match.viewFor(null);
            advanced = match.finishDeal(view.handNumber(), view.board().size());
        } else {
            advanced = match.advanceBoard() || match.tick();
        }
        if (advanced && expired.isPresent()) {
            var d = expired.get();
            changed(d, d.amounts().callCost() == 0 ? Action.CHECK : Action.FOLD, 0, Source.TIMEOUT);
        } else if (advanced) changed();
        else if (reading != match.readingResult() || before / 1000 != remaining() / 1000) onDirty.run();
        return advanced;
    }

    private long decisionTime() {
        long left = match.remainingMillis();
        int seat = match.actor().orElse(-1);
        if (seat < 0 || !computers.isComputer(seat) && !isManaged(seat)) return left;
        return Math.max(0, CardTiming.AUTO_ACTION_MS - (TexasHoldem.DECISION_MILLIS - left));
    }

    private long remaining() {
        return decisionTime() + match.resultRemainingMillis();
    }

    // 下一次决定独立生成凭据，不能按上一次序号提前提交。
    private void renewToken() {
        long previous = token;
        do token = ThreadLocalRandom.current().nextLong(); while (token == 0 || token == previous);
    }

    private void changed() {
        changed(null, null, 0, Source.SYSTEM);
    }

    private void changed(BetDecision decision, Action action, long target, Source source) {
        ready.clear();
        presentation.advance(match, lastTick, decision, action, target, source);
        renewToken();
        publishResult();
        if (match.finished()) onSettled.run();
        onDirty.run();
    }

    public void markOnline(UUID player) {
        if (presence.get(seatOf(player).orElse(-1)) == Presence.OFFLINE) updatePresence(player, Presence.AWAY);
    }

    public boolean updatePresence(UUID player, Presence state) {
        int seat = seatOf(player).orElse(-1);
        return seat >= 0 && !computers.isComputer(seat) && changePresence(seat, state);
    }

    public boolean updateComputerPresence(int seat, boolean seated) {
        return computers.isComputer(seat) && changePresence(seat, seated ? Presence.SEATED : Presence.AWAY);
    }

    private boolean changePresence(int seat, Presence state) {
        if (state == null || presence.get(seat) == state || !isActive()) return false;
        tick();
        if (!isActive()) return false;
        if (presence.get(seat) == Presence.SEATED) ready.remove(seat);
        presence.put(seat, state);
        return changedSeats();
    }

    public boolean resume(UUID player) {
        int seat = seatOf(player).orElse(-1);
        if (!isActive() || !paused() || needsMaidReplacement() || presence.get(seat) != Presence.SEATED
                || !controls.allowsPlayer(seat, player)) return false;
        resumeClock();
        return changedSeats();
    }

    private void resumeClock() {
        long now = Math.max(lastTick, clock.getAsLong());
        presentation.shift(now - lastTick);
        lastTick = now;
        match.resume();
    }

    private boolean changedSeats() {
        // 在桌的是电脑或女仆时仍应冻结发牌、结果、思考时间和离线计时。
        if (presence.keySet().stream().noneMatch(this::seatedHuman)) {
            match.pause();
        } else if (paused() && presence.values().stream().allMatch(p -> p == Presence.SEATED)) {
            resumeClock();
        }
        renewToken();
        revision++;
        disconnects.reconcile(this);
        if (!advanceIfReady()) onDirty.run();
        return true;
    }

    public boolean assignComputer(int seat, SeatControl control, ComputerRole role, long seed) {
        if (role == ComputerRole.DISCONNECTED_PLAYER) {
            return !computers.isComputer(seat) && controls.assign(seat, control, HoldemStrategy::protect);
        }
        var random = new Random(seed);
        return computers.isComputer(seat) && controls.assign(seat, control, input -> HoldemStrategy.choose(input, random));
    }

    public boolean replaceMaid(int seat, ComputerAppearance appearance) {
        tick();
        var next = SeatSession.replaceMaidDriver(this, seat, appearance);
        if (next.isEmpty()) return false;
        // 只换操作者与公开名。原参赛 UUID、行动窗口、底牌和各层底池均保持不变。
        var labels = new HashMap<>(names);
        labels.put(computers.maids().get(seat), appearance.publicName());
        names = Map.copyOf(labels);
        computers = next.get();
        presence.put(seat, Presence.SEATED);
        return changedSeats();
    }

    public void maidAvailabilityChanged() {
        revision++;
        onDirty.run();
    }

    public void managedChanged(int seat, boolean active) {
        revision++;
        onDirty.run();
    }
}
