package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.ColorCardsGame;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;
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
import java.util.UUID;
import java.util.function.LongSupplier;
import javax.annotation.Nullable;

/**
 * 绑定到单张桌子的四色牌服务端对局会话。
 * 负责驱动引擎操作、超时推进、席位椅位映射与终局/脏标回调，不直接处理网络发包或方块读写。
 */
public final class ColorCardsSession implements SeatSession {
    private static final ColorCardsGame.Reply REJECTED = new ColorCardsGame.Reply(false, false);

    private final UUID tableId;
    private final UUID roundId;
    private final ColorCardsGame game;
    private final Map<Integer, Integer> seatChairs;
    private final Map<UUID, String> playerNames;
    private final Runnable onSettled;
    private final Runnable onDirty;
    private final PendingTabletopActions pending = new PendingTabletopActions();
    private boolean openingPending;
    private boolean settled;
    // 只在座位关系或暂停状态变化时更新；读档时重新起号，不写入存档。
    private long manageRevision = java.util.concurrent.ThreadLocalRandom.current().nextLong();
    private long announceSeq;
    @Nullable private UUID announcedPlayer;

    private ColorCardsSession(UUID tableId, ColorCardsGame game, Map<Integer, Integer> seatChairs,
                              Map<UUID, String> playerNames, long announceSeq, @Nullable UUID announcedPlayer,
                              Runnable onSettled, Runnable onDirty, boolean newRound) {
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
    }

    public static ColorCardsSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                          long seed, Runnable onSettled) {
        return start(tableId, members, names, seed, onSettled, () -> {});
    }

    public static ColorCardsSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                          long seed, Runnable onSettled, Runnable onDirty) {
        return new ColorCardsSession(tableId, ColorCardsGame.start(members, seed), chairsFrom(members),
                names, 0L, null, onSettled, onDirty, true);
    }

    static ColorCardsSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                   RoundRandom random, LongSupplier clockMillis, Runnable onSettled) {
        return new ColorCardsSession(tableId, ColorCardsGame.start(members, random, clockMillis),
                chairsFrom(members), names, 0L, null, onSettled, () -> {}, true);
    }

    public static ColorCardsSession restore(UUID tableId, ColorCardsSave save, Map<Integer, Integer> seatChairs,
                                            Map<UUID, String> playerNames, long announceSeq,
                                            @Nullable UUID announcedPlayer, Runnable onSettled, Runnable onDirty)
            throws SnapshotException {
        return new ColorCardsSession(tableId, ColorCardsGame.restore(save), seatChairs, playerNames,
                announceSeq, announcedPlayer, onSettled, onDirty, false);
    }

    public static ColorCardsSession restore(UUID tableId, ColorCardsSave save, Map<Integer, Integer> seatChairs,
                                     Map<UUID, String> playerNames, long announceSeq,
                                     @Nullable UUID announcedPlayer, LongSupplier clockMillis,
                                     Runnable onSettled, Runnable onDirty) throws SnapshotException {
        return new ColorCardsSession(tableId, ColorCardsGame.restore(save, clockMillis), seatChairs, playerNames,
                announceSeq, announcedPlayer, onSettled, onDirty, false);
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
        return game.view(viewer);
    }

    public ColorCardsGame.Reply play(UUID actor, Token token, List<String> cardIds) {
        if (settled) return REJECTED;
        return finishAction(actor, game.playWithEvents(actor, token, cardIds));
    }

    public ColorCardsGame.Reply chooseColor(UUID actor, Token token, CardColor color) {
        if (settled) return REJECTED;
        return finishAction(actor, game.chooseColorWithEvents(actor, token, color));
    }

    public ColorCardsGame.Reply act(UUID actor, Token token, Action action) {
        if (settled) return REJECTED;
        return finishAction(actor, game.actWithEvents(actor, token, action));
    }

    private ColorCardsGame.Reply finishAction(UUID actor, ColorCardsGame.ActionResult result) {
        var reply = result.reply();
        if (!reply.accepted()) return reply;
        pending.add(result.action());
        if (reply.announceOne()) {
            announceSeq++;
            announcedPlayer = actor;
        }
        checkSettled();
        onDirty.run();
        return reply;
    }

    // 只在新局第一轮分发时取一次。读档即使仍在准备期，也不重播发牌。
    private boolean consumeOpening() {
        boolean pending = openingPending;
        openingPending = false;
        return pending && game.preparing() && !game.paused();
    }

    public record DispatchFrame(List<PublicAction> actions, boolean opening) {}

    /** 每刻由桌面分发统一取走动作和开局标志，旁观人数不影响消费次数。 */
    public DispatchFrame drainFrame() {
        return new DispatchFrame(pending.drain(), consumeOpening());
    }

    public boolean tick() {
        if (settled) return false;
        var result = game.tickWithEvents();
        if (result.advanced()) {
            pending.add(result.action());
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
        if (settled) return false;
        return finishPresenceChange(game.updatePresence(playerId, state));
    }

    public boolean resume(UUID playerId) {
        if (settled) return false;
        return finishPresenceChange(game.resume(playerId));
    }

    public boolean yieldSeat(UUID actor) {
        if (settled) return false;
        return finishPresenceChange(game.yieldSeat(actor));
    }

    public boolean canTakeOver(int seat, UUID candidate, boolean allowOfflineReplacement) {
        return !settled && game.canTakeOver(seat, candidate, allowOfflineReplacement);
    }

    public boolean takeOverSeat(int seat, UUID newOperator, String name, boolean allowOfflineReplacement) {
        if (settled) return false;
        boolean changed = game.takeOverSeat(seat, newOperator, allowOfflineReplacement);
        if (changed && name != null && !name.isBlank()) playerNames.put(newOperator, name);
        return finishPresenceChange(changed);
    }

    private boolean finishPresenceChange(boolean changed) {
        if (!changed) return false;
        manageRevision++;
        // 恢复旧无解惩罚可能连续自动摸牌直至僵局。用恢复后的快照同步，不重播旧动作。
        checkSettled();
        onDirty.run();
        return true;
    }

    private void checkSettled() {
        if (!settled && game.view(null).settlement().isPresent()) {
            settled = true;
            onSettled.run();
        }
    }
}
