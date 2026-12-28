package dev.gameplat.common.game.texasholdem.session;

import dev.gameplat.common.game.DisconnectTracker;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemTime;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.control.SeatControls;
import dev.gameplat.engine.control.TurnWindow;
import dev.gameplat.engine.games.texasholdem.HoldemMatch;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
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
    private final Map<UUID, String> names;
    private final Map<Integer, Presence> presence = new HashMap<>();
    private final SeatControls<Void, Void> controls;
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
        if (!computers.ranked()) throw new IllegalArgumentException("Expected human players");
        return new HoldemSession(tableId, UUID.randomUUID(), members, names, seed, null, false, clock, settled, dirty);
    }

    public static HoldemSession restore(UUID tableId, UUID roundId, List<Member> members, Map<UUID, String> names,
                                        HoldemSnapshot state, boolean notified, LongSupplier clock,
                                        Runnable settled, Runnable dirty) {
        return new HoldemSession(tableId, roundId, members, names, 0, Objects.requireNonNull(state),
                notified, clock, settled, dirty);
    }

    private HoldemSession(UUID tableId, UUID roundId, List<Member> members, Map<UUID, String> names, long seed,
                          HoldemSnapshot state, boolean notified, LongSupplier clock, Runnable settled, Runnable dirty) {
        this.tableId = Objects.requireNonNull(tableId);
        this.roundId = Objects.requireNonNull(roundId);
        this.members = List.copyOf(members);
        var labels = new HashMap<>(names);
        for (var member : this.members) {
            labels.putIfAbsent(member.playerId(), member.playerId().toString().substring(0, 8));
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
                : new HoldemMatch(this.members, state, () -> lastTick);
        if (notified && match.finalScore().isEmpty()) throw new IllegalArgumentException("Premature result");
        presentation = new HandPresentation(match, lastTick, state != null);
        this.notified = notified;
        renewToken();
        for (var m : members) presence.put(m.seatId(), state == null ? Presence.SEATED : Presence.OFFLINE);
        controls = new SeatControls<>(tableId, roundId, new HumanSeats());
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
    public HoldemTime time() { return new HoldemTime(presentation.elapsed(lastTick), (int) remaining()); }
    public long token() { return token; }
    public long revision() { return revision; }
    public boolean resultNotified() { return notified; }
    public boolean paused() { return match.paused(); }
    public boolean isActive() { return !match.finished() && (!controls.closed() || match.finalScore().isPresent()); }
    public SeatControls<Void, Void> controls() { return controls; }
    public ComputerRoster computers() { return ComputerRoster.EMPTY; }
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
        if (action == null || expected != token || paused() || controls.closed()
                || presence.get(seat) != Presence.SEATED || !controls.allowsPlayer(seat, player)
                || match.decisionFor(seat).isEmpty()) return false;
        // 到期动作优先。超时后即使下一次仍轮到本人，也不能复用过期请求。
        tick();
        if (expected != token) return false;
        var decision = match.decisionFor(seat).orElseThrow();
        if (!match.submit(seat, decision.id(), action, target)) return false;
        changed();
        return true;
    }

    public boolean tick() {
        if (!isActive() || paused()) return false;
        long before = remaining();
        lastTick = Math.max(lastTick, clock.getAsLong());
        boolean advanced;
        // 只在发牌或全下补牌时阻塞。普通推注与下一席并行，客户端不参与放行。
        if ((match.showingDeal() || match.bettingEnd().isPresent() && before == 0 && motion().fromBoard() < 5)
                && !presentation.ready(lastTick)) return false;
        if (match.showingDeal()) {
            var view = match.viewFor(null);
            advanced = match.finishDeal(view.handNumber(), view.board().size());
        } else {
            advanced = match.tick();
        }
        if (advanced) changed();
        else if (before / 1000 != remaining() / 1000) onDirty.run();
        return advanced;
    }

    private long remaining() {
        return match.remainingMillis() + match.resultRemainingMillis();
    }

    // 下一次决定独立生成凭据，不能按上一次序号提前提交。
    private void renewToken() {
        long previous = token;
        do token = ThreadLocalRandom.current().nextLong(); while (token == 0 || token == previous);
    }

    private void changed() {
        presentation.advance(match, lastTick);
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
        if (seat < 0 || state == null || presence.get(seat) == state || !isActive()) return false;
        tick();
        if (!isActive()) return false;
        presence.put(seat, state);
        if (!presence.containsValue(Presence.SEATED)) match.pause();
        else if (paused() && presence.values().stream().allMatch(p -> p == Presence.SEATED)) resumeClock();
        return changedSeats();
    }

    public boolean resume(UUID player) {
        int seat = seatOf(player).orElse(-1);
        if (!isActive() || !paused() || presence.get(seat) != Presence.SEATED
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
        renewToken();
        revision++;
        disconnects.reconcile(this);
        onDirty.run();
        return true;
    }

    // 目前只有真人席。断线保留本人，未归位时仍走正常的超时过牌或弃牌。
    public boolean assignComputer(int seat, SeatControl control, SeatControl.ComputerRole role, long seed) { return false; }
    public boolean replaceMaid(int seat, ComputerAppearance appearance) { return false; }
    public boolean updateComputerPresence(int seat, boolean seated) { return false; }
    public void maidAvailabilityChanged() {}
    public void managedChanged(int seat, boolean active) {}

    private final class HumanSeats implements SeatControls.Port<Void, Void> {
        public Optional<UUID> participant(int seat) {
            return members.stream().filter(m -> m.seatId() == seat).map(Member::playerId).findFirst();
        }
        public Optional<TurnWindow> window(int seat, UUID player) { return Optional.empty(); }
        public Optional<Void> input(int seat, UUID player) { return Optional.empty(); }
        public boolean submit(int seat, UUID player, long number, Void intent) { return false; }
    }
}
