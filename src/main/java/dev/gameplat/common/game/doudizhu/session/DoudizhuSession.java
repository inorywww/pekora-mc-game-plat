package dev.gameplat.common.game.doudizhu.session;

import dev.gameplat.common.game.DisconnectTracker;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.control.SeatControl.ComputerRole;
import dev.gameplat.engine.control.SeatControl.Driver;
import dev.gameplat.engine.control.SeatControls;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.games.doudizhu.ai.DoudizhuInput;
import dev.gameplat.engine.games.doudizhu.ai.DoudizhuIntent;
import dev.gameplat.engine.games.doudizhu.ai.DoudizhuStrategy;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.games.doudizhu.round.RoundSnapshot;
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

/** 单桌服务端会话。逻辑席位在整局中固定，操作者和在座状态由服务端独立核对。 */
public final class DoudizhuSession implements SeatSession {
    private ComputerRoster computers;
    private final UUID tableId;
    private final UUID roundId;
    private final DoudizhuRound round;
    private final SeatControls<DoudizhuInput, DoudizhuIntent> controls;
    private final DisconnectTracker disconnects;
    private final Map<Integer, Integer> chairs;
    private final Map<Integer, UUID> operators;
    private final Map<UUID, Integer> history;
    private final Map<UUID, String> names;
    private final Map<Integer, Presence> presence = new HashMap<>();
    private final Runnable onSettled;
    private final Runnable onDirty;
    private Consumer<DoudizhuSession> onResult;
    private final LongSupplier clock;
    private long lastTick;
    private long manageRevision = ThreadLocalRandom.current().nextLong();
    private boolean paused;
    private int announcedDeal;

    public static DoudizhuSession start(UUID tableId, List<Member> members, Map<UUID, String> names, long seed,
                                         Runnable onSettled, Runnable onDirty) {
        return start(tableId, members, names, seed, MILLIS, onSettled, onDirty);
    }

    public static DoudizhuSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                         ComputerRoster computers, long seed, Runnable onSettled, Runnable onDirty) {
        return start(tableId, members, names, computers, seed, MILLIS, onSettled, onDirty);
    }

    static DoudizhuSession start(UUID tableId, List<Member> members, Map<UUID, String> names, long seed,
                                  LongSupplier clock, Runnable onSettled, Runnable onDirty) {
        return start(tableId, members, names, ComputerRoster.EMPTY, seed, clock, onSettled, onDirty);
    }

    public static DoudizhuSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                         ComputerRoster computers, long seed, LongSupplier clock,
                                         Runnable onSettled, Runnable onDirty) {
        var round = DoudizhuRound.seeded(new DoudizhuSeats(members), seed);
        var chairs = new HashMap<Integer, Integer>();
        var operators = new HashMap<Integer, UUID>();
        var history = new HashMap<UUID, Integer>();
        for (var member : members) {
            chairs.put(member.seatId(), member.chairIndex());
            operators.put(member.seatId(), member.playerId());
            history.put(member.playerId(), member.seatId());
        }
        return new DoudizhuSession(tableId, UUID.randomUUID(), new SeatBindings(chairs, operators, history, names),
                round, computers, false, clock, onSettled, onDirty);
    }

    public static DoudizhuSession restore(UUID tableId, UUID roundId, SeatBindings bindings,
                                           RoundSnapshot snapshot, Runnable onSettled, Runnable onDirty) {
        return restore(tableId, roundId, bindings, snapshot, MILLIS, onSettled, onDirty);
    }

    static DoudizhuSession restore(UUID tableId, UUID roundId, SeatBindings bindings,
                                   RoundSnapshot snapshot, LongSupplier clock, Runnable onSettled, Runnable onDirty) {
        return restore(tableId, roundId, bindings, snapshot, ComputerRoster.EMPTY, clock, onSettled, onDirty);
    }

    public static DoudizhuSession restore(UUID tableId, UUID roundId, SeatBindings bindings, RoundSnapshot snapshot,
                                           ComputerRoster computers, LongSupplier clock, Runnable onSettled, Runnable onDirty) {
        var round = DoudizhuRound.restore(bindings.order(), snapshot);
        // 重载时不能复用旧连接的请求序号，也不根据上次保存的在线状态恢复操作权限。
        return new DoudizhuSession(tableId, roundId, bindings, round, computers, true, clock, onSettled, onDirty);
    }

    private DoudizhuSession(UUID tableId, UUID roundId, SeatBindings bindings, DoudizhuRound round,
                             ComputerRoster computers, boolean restoring, LongSupplier clock, Runnable onSettled, Runnable onDirty) {
        this.computers = computers;
        this.tableId = Objects.requireNonNull(tableId);
        this.roundId = Objects.requireNonNull(roundId);
        this.round = round;
        this.chairs = bindings.chairs();
        this.operators = new HashMap<>(bindings.operators());
        this.history = new HashMap<>(bindings.history());
        this.names = new HashMap<>(bindings.names());
        this.onSettled = Objects.requireNonNull(onSettled);
        announcedDeal = restoring ? round.dealNumber() : 0;
        this.onDirty = Objects.requireNonNull(onDirty);
        this.clock = clock;
        lastTick = clock.getAsLong();
        paused = restoring && isActive();
        for (int seat : chairs.keySet()) {
            var initial = restoring && !computers.isComputer(seat) ? Presence.OFFLINE : Presence.SEATED;
            if (restoring && computers.maids().containsKey(seat)) initial = Presence.AWAY;
            presence.put(seat, initial);
        }
        controls = new SeatControls<>(tableId, roundId,
                new DoudizhuControlPort(this, bindings.order().counterclockwise()));
        // 仅累计规则实际推进过的时间。存档也以这一刻的剩余时限为准。
        disconnects = new DisconnectTracker(() -> lastTick);
        SeatSession.bindComputers(this, chairs.size());
        if (round.settlement().isPresent()) controls.close();
        disconnects.reconcile(this);
    }

    /** 每桌每刻在分发前取一次。已加载的牌局、迟到的连接均只看静态快照。 */
    public boolean takeNewDeal() {
        if (announcedDeal == round.dealNumber()) return false;
        announcedDeal = round.dealNumber();
        return round.phase() == Phase.DEAL && !paused;
    }

    public UUID tableId() { return tableId; }
    public UUID roundId() { return roundId; }
    public ComputerRoster computers() { return computers; }
    public SeatControls<DoudizhuInput, DoudizhuIntent> controls() { return controls; }
    public DisconnectTracker disconnects() { return disconnects; }
    public Set<Integer> seatIds() { return chairs.keySet(); }

    @Override
    public void managedChanged(int seat, boolean active) {
        // 托管只改变操作者。保留其他席正在使用的加倍窗口和本席已提交的选择。
        managementChanged();
    }

    @Override
    public void maidAvailabilityChanged() {
        managementChanged();
    }

    private void managementChanged() {
        manageRevision++;
        onDirty.run();
    }

    @Override
    public boolean assignComputer(int seat, SeatControl control, ComputerRole role, long strategySeed) {
        return controls.assign(seat, control, new DoudizhuStrategy(role, strategySeed));
    }

    public DoudizhuRound round() { return round; }
    public boolean isActive() { return round.phase() != Phase.SETTLED; }
    public boolean isSettled() { return !isActive(); }
    public boolean paused() { return paused; }
    public long manageRevision() { return manageRevision; }
    public SeatBindings bindings() { return new SeatBindings(chairs, operators, history, names); }
    public Map<Integer, Integer> seatChairs() { return chairs; }
    public Optional<Presence> presence(int seat) { return Optional.ofNullable(presence.get(seat)); }
    public Optional<UUID> operator(int seat) { return Optional.ofNullable(operators.get(seat)); }
    public boolean isVacant(int seat) { return chairs.containsKey(seat) && !operators.containsKey(seat); }
    public boolean hasParticipant(UUID player) { return seatOf(player).isPresent(); }

    public OptionalInt chairOfSeat(int seat) {
        var chair = chairs.get(seat);
        return chair == null ? OptionalInt.empty() : OptionalInt.of(chair);
    }

    public OptionalInt seatOf(UUID player) {
        var seat = history.get(player);
        return seat != null && player.equals(operators.get(seat)) ? OptionalInt.of(seat) : OptionalInt.empty();
    }

    public String playerName(UUID player) {
        return player == null ? "" : names.getOrDefault(player, player.toString().substring(0, 8));
    }

    /** 末手已定胜负，不能等到终局展示结束才记账。读回展示中的旧局时立即补交。 */
    public void whenResultReady(Consumer<DoudizhuSession> handler) {
        onResult = Objects.requireNonNull(handler);
        publishResult();
    }

    private void publishResult() {
        if (round.settlement().isEmpty()) return;
        controls.close();
        if (onResult == null) return;
        var handler = onResult;
        onResult = null;
        handler.accept(this);
    }

    public boolean act(UUID actor, long window, Action action, List<PokerCard> cards) {
        return submit(seatOf(actor).orElse(-1), actor, window, action, cards, Driver.PLAYER);
    }

    boolean submit(int seat, UUID actor, long window, Action action, List<PokerCard> cards, Driver driver) {
        if (cards == null || action == null || !canSubmit(seat, actor, driver)) return false;
        // 策略执行期间可能到期。只补推规则时钟，不在提交过程中再次调度电脑。
        tick();
        if (round.window() != window || !canSubmit(seat, actor, driver)) return false;
        boolean accepted = action == Action.PLAY ? round.play(seat, window, cards)
                : cards.isEmpty() && round.act(seat, window, action);
        if (accepted) {
            publishResult();
            onDirty.run();
        }
        return accepted;
    }

    boolean canSubmit(int seat, UUID actor, Driver driver) {
        if (paused) return false;
        boolean seated = presence.get(seat) == Presence.SEATED;
        if (driver == Driver.PLAYER) return seated && controls.allowsPlayer(seat, actor);
        if (!seated && !isManaged(seat)) return false;
        return controls.current(seat).filter(control -> control.driver() == driver
                && control.participant().equals(actor)).isPresent();
    }

    public boolean tick() {
        if (!isActive() || paused) return false;
        long now = clock.getAsLong();
        if (now <= lastTick) return false;
        long window = round.window();
        long remaining = round.remainingMillis();
        round.advance(now - lastTick);
        lastTick = now;
        boolean changed = round.window() != window;
        if (changed) publishResult();
        if (isSettled()) onSettled.run();
        if (changed || remaining / 1000 != round.remainingMillis() / 1000) onDirty.run();
        return changed;
    }

    public void markOnline(UUID player) {
        if (seatOf(player).isPresent() && presence.get(history.get(player)) == Presence.OFFLINE) {
            updatePresence(player, Presence.AWAY);
        }
    }

    public boolean updatePresence(UUID player, Presence state) {
        var seat = seatOf(player);
        return seat.isPresent() && !computers.isComputer(seat.getAsInt()) && changePresence(seat.getAsInt(), state);
    }

    @Override
    public boolean updateComputerPresence(int seat, boolean seated) {
        return computers.isComputer(seat) && changePresence(seat, seated ? Presence.SEATED : Presence.AWAY);
    }

    @Override
    public boolean replaceMaid(int seat, ComputerAppearance appearance) {
        tick();
        var next = SeatSession.replaceMaidDriver(this, seat, appearance);
        if (next.isEmpty()) return false;
        computers = next.get();
        names.put(operators.get(seat), appearance.publicName());
        presence.put(seat, Presence.SEATED);
        return changedSeats();
    }

    private boolean changePresence(int seat, Presence state) {
        if (!isActive() || state == null || presence.get(seat) == state) return false;
        tick();
        if (!isActive()) return false;
        presence.put(seat, state);
        return changedSeats();
    }

    private boolean seated(UUID player) {
        var seat = seatOf(player);
        return seat.isPresent() && presence.get(seat.getAsInt()) == Presence.SEATED
                && controls.allowsPlayer(seat.getAsInt(), player);
    }

    public boolean resume(UUID player) {
        if (!paused || !seated(player) || needsMaidReplacement()) return false;
        paused = false;
        lastTick = clock.getAsLong();
        return changedSeats();
    }

    public boolean yieldSeat(UUID actor) {
        if (!seated(actor) || round.settlement().isPresent()) return false;
        tick();
        if (round.settlement().isPresent()) return false;
        int seat = history.get(actor);
        controls.revoke(seat);
        operators.remove(seat);
        presence.put(seat, Presence.OFFLINE);
        return changedSeats();
    }

    public boolean canTakeOver(int seat, UUID candidate, boolean allowOfflineReplacement) {
        if (computers.isComputer(seat) || round.settlement().isPresent() || candidate == null || !chairs.containsKey(seat)
                || hasParticipant(candidate) || history.getOrDefault(candidate, seat) != seat) return false;
        return isVacant(seat) || allowOfflineReplacement && presence.get(seat) == Presence.OFFLINE;
    }

    public boolean takeOverSeat(int seat, UUID player, String name, boolean allowOfflineReplacement) {
        if (name != null && name.length() > SeatBindings.NAME_LIMIT) return false;
        if (!canTakeOver(seat, player, allowOfflineReplacement)) return false;
        tick();
        if (round.settlement().isPresent()) return false;
        controls.revoke(seat);
        history.put(player, seat);
        operators.put(seat, player);
        if (name != null && !name.isBlank()) names.put(player, name);
        presence.put(seat, Presence.SEATED);
        return changedSeats();
    }

    private boolean changedSeats() {
        if (chairs.keySet().stream().noneMatch(id -> !computers.isComputer(id) && presence.get(id) == Presence.SEATED)) {
            paused = true;
        } else if (paused && presence.values().stream().allMatch(p -> p == Presence.SEATED)) {
            lastTick = clock.getAsLong();
            paused = false;
        }
        manageRevision++;
        round.renewWindow();
        disconnects.reconcile(this);
        onDirty.run();
        return true;
    }
}
