package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.common.game.DisconnectTracker;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.control.SeatControl.ComputerRole;
import dev.gameplat.engine.control.SeatControls;
import dev.gameplat.engine.games.colorcards.ColorCardsGame;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsInput;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsIntent;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsStrategy;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import javax.annotation.Nullable;

/**
 * 绑定到单张桌子的四色牌服务端对局会话。
 * 负责驱动引擎操作、超时推进、席位椅位映射与终局/脏标回调，不直接处理网络发包或方块读写。
 */
public final class ColorCardsSession implements SeatSession {
    /** 保存、暂停或推进时，托管只累计到规则刚刚检查过的时间，不能另取一个稍晚的截止点。 */
    private static final class RuleClock implements LongSupplier {
        private final LongSupplier source;
        private long sampled;

        RuleClock(LongSupplier source) {
            this.source = source;
        }

        @Override public long getAsLong() {
            sampled = source.getAsLong();
            return sampled;
        }
    }

    private static final ColorCardsGame.Reply REJECTED = new ColorCardsGame.Reply(false, false);

    private final UUID tableId;
    private final UUID roundId;
    private final ColorCardsGame game;
    private ComputerRoster computers;
    private final DisconnectTracker disconnects;
    private final ColorCardsControlPort port;
    private final SeatControls<ColorCardsInput, ColorCardsIntent> controls;
    private final Map<Integer, Integer> seatChairs;
    private final Map<UUID, String> playerNames;
    private final Runnable onSettled;
    @Nullable private Consumer<ColorCardsSession> onResult;
    private final Runnable onDirty;
    private final PendingTabletopActions pending = new PendingTabletopActions();
    private boolean openingPending;
    private boolean settled;
    // 座位关系、托管或暂停状态变化时更新，读档时重新起号。
    private long manageRevision = java.util.concurrent.ThreadLocalRandom.current().nextLong();
    private long announceSeq;
    @Nullable private UUID announcedPlayer;

    private ColorCardsSession(UUID tableId, ColorCardsGame game, Map<Integer, Integer> seatChairs,
                              Map<UUID, String> playerNames, long announceSeq, @Nullable UUID announcedPlayer,
                              Runnable onSettled, Runnable onDirty, boolean newRound, ComputerRoster computers,
                              RuleClock clock) {
        this.computers = computers;
        this.disconnects = new DisconnectTracker(() -> clock.sampled);
        this.openingPending = newRound;
        this.tableId = Objects.requireNonNull(tableId, "tableId");
        this.game = Objects.requireNonNull(game, "game");
        this.roundId = game.view(null).roundId();
        this.seatChairs = Map.copyOf(seatChairs);
        this.playerNames = new HashMap<>(Objects.requireNonNull(playerNames, "playerNames"));
        this.announceSeq = announceSeq;
        this.announcedPlayer = announcedPlayer;
        this.onSettled = Objects.requireNonNull(onSettled, "onSettled");
        this.onDirty = Objects.requireNonNull(onDirty, "onDirty");
        this.settled = game.view(null).settlement().isPresent();
        this.port = new ColorCardsControlPort(this, game);
        this.controls = new SeatControls<>(tableId, roundId, port);
        SeatSession.bindComputers(this, seatChairs.size());
        if (settled) controls.close();
        disconnects.reconcile(this);
    }

    public static ColorCardsSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                          long seed, Runnable onSettled) {
        return start(tableId, members, names, seed, onSettled, () -> {});
    }

    public static ColorCardsSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                          long seed, Runnable onSettled, Runnable onDirty) {
        return start(tableId, members, names, ComputerRoster.EMPTY, seed, onSettled, onDirty);
    }

    public static ColorCardsSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                          ComputerRoster computers, long seed, Runnable onSettled, Runnable onDirty) {
        var clock = new RuleClock(MILLIS);
        var game = ColorCardsGame.start(members, seed, computers.controlledSeats(), clock);
        return new ColorCardsSession(tableId, game, chairsFrom(members), names, 0L, null,
                onSettled, onDirty, true, computers, clock);
    }

    static ColorCardsSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                   RoundRandom random, LongSupplier clockMillis, Runnable onSettled) {
        var clock = new RuleClock(clockMillis);
        return new ColorCardsSession(tableId, ColorCardsGame.start(members, random, clock),
                chairsFrom(members), names, 0L, null, onSettled, () -> {}, true, ComputerRoster.EMPTY, clock);
    }

    public static ColorCardsSession restore(UUID tableId, ColorCardsSave save, Map<Integer, Integer> seatChairs,
                                            Map<UUID, String> playerNames, long announceSeq,
                                            @Nullable UUID announcedPlayer, Runnable onSettled, Runnable onDirty)
            throws SnapshotException {
        return restore(tableId, save, seatChairs, playerNames, announceSeq, announcedPlayer, MILLIS, onSettled, onDirty);
    }

    public static ColorCardsSession restore(UUID tableId, ColorCardsSave save, Map<Integer, Integer> seatChairs,
                                     Map<UUID, String> playerNames, long announceSeq,
                                     @Nullable UUID announcedPlayer, LongSupplier clockMillis,
                                     Runnable onSettled, Runnable onDirty) throws SnapshotException {
        return restore(tableId, save, seatChairs, playerNames, announceSeq, announcedPlayer,
                ComputerRoster.EMPTY, clockMillis, onSettled, onDirty);
    }

    public static ColorCardsSession restore(UUID tableId, ColorCardsSave save, Map<Integer, Integer> seatChairs,
                                            Map<UUID, String> playerNames, long announceSeq,
                                            @Nullable UUID announcedPlayer, ComputerRoster computers,
                                            LongSupplier clockMillis, Runnable onSettled, Runnable onDirty)
            throws SnapshotException {
        var clock = new RuleClock(clockMillis);
        var game = ColorCardsGame.restore(save, clock, computers.controlledSeats());
        // 重载时普通电脑无需实体。女仆必须等世界层按 UUID 确认实际归座。
        for (var maid : computers.maids().values()) game.updatePresence(maid, Presence.AWAY);
        return new ColorCardsSession(tableId, game, seatChairs, playerNames,
                announceSeq, announcedPlayer, onSettled, onDirty, false, computers, clock);
    }

    private static Map<Integer, Integer> chairsFrom(List<Member> members) {
        Map<Integer, Integer> map = new HashMap<>(members.size());
        for (Member member : members) {
            map.put(member.seatId(), member.chairIndex());
        }
        return map;
    }

    public long manageRevision() {
        return manageRevision;
    }

    public UUID tableId() {
        return tableId;
    }

    public UUID roundId() {
        return roundId;
    }

    @Override
    public ComputerRoster computers() { return computers; }

    @Override
    public DisconnectTracker disconnects() { return disconnects; }

    @Override
    public Set<Integer> seatIds() { return seatChairs.keySet(); }

    @Override
    public boolean paused() { return game.paused(); }

    @Override
    public void managedChanged(int seat, boolean active) {
        game.setManaged(seat, active);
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
    public SeatControls<ColorCardsInput, ColorCardsIntent> controls() {
        return controls;
    }

    @Override
    public boolean assignComputer(int seat, SeatControl control, ComputerRole role, long strategySeed) {
        // 四色牌代打仍正常争胜，选牌与反制没有额外限制。
        Objects.requireNonNull(role);
        return controls.assign(seat, control, new ColorCardsStrategy(strategySeed));
    }

    public boolean isActive() {
        return !settled;
    }

    public boolean isSettled() {
        return settled;
    }

    public ColorCardsTabletop tabletop() {
        var hands = game.publicSeats().stream()
                .map(s -> new ColorCardsTabletop.Hand(s.seat(), chairOfSeat(s.seat()).orElseThrow(),
                        Optional.ofNullable(s.player()), s.remaining()))
                .toList();
        var phase = settled ? ColorCardsTabletop.Phase.SETTLED
                : game.paused()
                ? ColorCardsTabletop.Phase.PAUSED : ColorCardsTabletop.Phase.PLAYING;
        return new ColorCardsTabletop(tableId, roundId, phase, game.publicPiles(), hands, game.publicTurn());
    }

    public ColorCardsSave exportSave() {
        return game.exportSnapshot();
    }

    public Map<Integer, Integer> seatChairs() {
        return seatChairs;
    }

    public OptionalInt chairOfSeat(int seat) {
        Integer chair = seatChairs.get(seat);
        return chair == null ? OptionalInt.empty() : OptionalInt.of(chair);
    }

    public OptionalInt seatOf(UUID playerId) {
        return game.seatOf(playerId);
    }

    public Optional<Presence> presence(int seat) {
        return game.presence(seat);
    }

    public boolean isVacant(int seat) {
        return game.isVacant(seat);
    }

    public boolean hasParticipant(UUID playerId) {
        return game.seatOf(playerId).isPresent();
    }

    public Map<UUID, String> playerNames() {
        return Map.copyOf(playerNames);
    }

    public String playerName(@Nullable UUID playerId) {
        if (playerId == null) return "";
        String name = playerNames.get(playerId);
        return name != null ? name : playerId.toString().substring(0, 8);
    }

    public long announceSeq() {
        return announceSeq;
    }

    public Optional<UUID> announcedPlayer() {
        return Optional.ofNullable(announcedPlayer);
    }

    public ColorCardsView view(@Nullable UUID viewer) {
        var seat = seatOf(viewer);
        return game.view(seat.isPresent() && controls.allowsPlayer(seat.getAsInt(), viewer) ? viewer : null);
    }

    public ColorCardsGame.Reply play(UUID actor, Token token, List<String> cardIds) {
        if (settled || !controls.allowsPlayer(token.seat(), actor)) return REJECTED;
        return finishAction(actor, game.playWithEvents(actor, token, cardIds));
    }

    public ColorCardsGame.Reply chooseColor(UUID actor, Token token, CardColor color) {
        if (settled || !controls.allowsPlayer(token.seat(), actor)) return REJECTED;
        return finishAction(actor, game.chooseColorWithEvents(actor, token, color));
    }

    public ColorCardsGame.Reply act(UUID actor, Token token, Action action) {
        if (settled || !controls.allowsPlayer(token.seat(), actor)) return REJECTED;
        return finishAction(actor, game.actWithEvents(actor, token, action));
    }

    ColorCardsGame.Reply finishAction(UUID actor, ColorCardsGame.ActionResult result) {
        var reply = result.reply();
        if (!reply.accepted()) return reply;
        recordAction(result.action());
        if (reply.announceOne()) {
            announceSeq++;
            announcedPlayer = actor;
        }
        checkSettled();
        onDirty.run();
        return reply;
    }

    private void recordAction(PublicAction action) {
        pending.add(action);
        port.record(action);
    }

    // 只在新局第一轮分发时取一次。读档即使仍在准备期，也不重播发牌。
    private boolean consumeOpening() {
        boolean pending = openingPending;
        openingPending = false;
        return pending && game.preparing() && !game.paused();
    }

    public record DispatchFrame(List<PublicAction> actions, boolean opening) {}

    /** 每刻由桌面分发统一取走动作和开局标志，附近人数不影响消费次数。 */
    public DispatchFrame drainFrame() {
        return new DispatchFrame(pending.drain(), consumeOpening());
    }

    public boolean tick() {
        if (settled) return false;
        var result = game.tickWithEvents();
        if (result.advanced()) {
            recordAction(result.action());
            checkSettled();
            onDirty.run();
        }
        return result.advanced();
    }

    /** 登录和区块重载只恢复在线状态，归座仍须通过实体挂载。 */
    public void markOnline(UUID playerId) {
        var seat = seatOf(playerId);
        if (seat.isPresent() && presence(seat.getAsInt()).orElse(null) == Presence.OFFLINE) {
            updatePresence(playerId, Presence.AWAY);
        }
    }

    public boolean updatePresence(UUID playerId, Presence state) {
        if (settled || computers.isComputer(seatOf(playerId).orElse(-1))) return false;
        return finishPresenceChange(game.updatePresence(playerId, state));
    }

    @Override
    public boolean updateComputerPresence(int seat, boolean seated) {
        if (settled || !computers.isComputer(seat)) return false;
        return finishPresenceChange(game.updatePresence(game.participant(seat).orElseThrow(),
                seated ? Presence.SEATED : Presence.AWAY));
    }

    @Override
    public boolean replaceMaid(int seat, ComputerAppearance appearance) {
        var next = SeatSession.replaceMaidDriver(this, seat, appearance);
        if (next.isEmpty()) return false;
        UUID participant = computers.maids().get(seat);
        computers = next.get();
        playerNames.put(participant, appearance.publicName());
        // 按同一参赛身份继承手牌和时限。原本在座时也要作废旧管理确认。
        game.updatePresence(participant, Presence.SEATED);
        return finishPresenceChange(true);
    }

    public boolean resume(UUID playerId) {
        if (settled || needsMaidReplacement() || !controls.allowsPlayer(seatOf(playerId).orElse(-1), playerId)) return false;
        return finishPresenceChange(game.resume(playerId));
    }

    public boolean yieldSeat(UUID actor) {
        int seat = seatOf(actor).orElse(-1);
        if (settled || !controls.allowsPlayer(seat, actor) || !game.yieldSeat(actor)) return false;
        controls.revoke(seat);
        return finishPresenceChange(true);
    }

    public boolean canTakeOver(int seat, UUID candidate, boolean allowOfflineReplacement) {
        return !settled && game.canTakeOver(seat, candidate, allowOfflineReplacement);
    }

    public boolean takeOverSeat(int seat, UUID newOperator, String name, boolean allowOfflineReplacement) {
        if (settled) return false;
        boolean changed = game.takeOverSeat(seat, newOperator, allowOfflineReplacement);
        if (changed) controls.revoke(seat);
        if (changed && name != null && !name.isBlank()) playerNames.put(newOperator, name);
        return finishPresenceChange(changed);
    }

    private boolean finishPresenceChange(boolean changed) {
        if (!changed) return false;
        disconnects.reconcile(this);
        manageRevision++;
        // 恢复后从当前窗口的剩余时间继续，只同步快照，不重播旧动作。
        checkSettled();
        onDirty.run();
        return true;
    }

    /** 四色牌在终局时确定结果，先记账再重建准备房间。 */
    public void whenResultReady(Consumer<ColorCardsSession> handler) {
        onResult = Objects.requireNonNull(handler);
    }

    private void checkSettled() {
        if (!settled && game.view(null).settlement().isPresent()) {
            settled = true;
            controls.close();
            var handler = onResult;
            onResult = null;
            if (handler != null) handler.accept(this);
            onSettled.run();
        }
    }
}
