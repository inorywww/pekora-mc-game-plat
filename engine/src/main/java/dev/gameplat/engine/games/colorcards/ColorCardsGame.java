package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.control.ThinkTime;
import dev.gameplat.engine.control.TurnWindow;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** 服务端单线程入口。身份、成员与时钟由宿主提供，每次开局生成独立对局 ID。 */
public final class ColorCardsGame {
    public record Reply(boolean accepted, boolean announceOne) {}

    /** 只返回本次请求的事件，拒绝时为空，不在牌局中缓存上次动作。 */
    public record ActionResult(Reply reply, PublicAction action) {}

    public record TickResult(boolean advanced, PublicAction action) {}

    private final UUID id;
    private final RoundSeats seats;
    private final ColorCardsRound round;

    public static ColorCardsGame start(List<Member> members, long seed) {
        return start(members, seed, Set.of());
    }

    public static ColorCardsGame start(List<Member> members, long seed, Set<Integer> computerSeats) {
        return start(members, seed, computerSeats, DecisionTimeout.MONOTONIC_MILLIS);
    }

    public static ColorCardsGame start(List<Member> members, long seed, Set<Integer> computerSeats, LongSupplier clock) {
        RoundSeats seats = new RoundSeats(members, computerSeats);
        return new ColorCardsGame(UUID.randomUUID(), seats, RoundRandom.seeded(seed, seats.clockwise()), clock);
    }

    public static ColorCardsGame start(List<Member> members, RoundRandom random, LongSupplier clockMillis) {
        return new ColorCardsGame(UUID.randomUUID(), new RoundSeats(members), random, clockMillis);
    }

    public static ColorCardsGame restore(ColorCardsSave save) throws SnapshotException {
        return restore(save, DecisionTimeout.MONOTONIC_MILLIS);
    }

    public static ColorCardsGame restore(ColorCardsSave save, LongSupplier clockMillis) throws SnapshotException {
        return restore(save, clockMillis, Set.of());
    }

    public static ColorCardsGame restore(ColorCardsSave save, LongSupplier clockMillis, Set<Integer> computerSeats)
            throws SnapshotException {
        ColorCardsRound.Restored restored = ColorCardsRound.restore(save, clockMillis, computerSeats);
        return new ColorCardsGame(restored.roundId(), restored.seats(), restored.round());
    }

    private ColorCardsGame(UUID id, RoundSeats seats, RoundRandom random, LongSupplier clockMillis) {
        this.id = id;
        this.seats = seats;
        this.round = new ColorCardsRound(id, seats, random, clockMillis);
    }

    private ColorCardsGame(UUID id, RoundSeats seats, ColorCardsRound round) {
        this.id = id;
        this.seats = seats;
        this.round = round;
    }

    public ColorCardsSave exportSnapshot() {
        return round.exportSave(id, seats);
    }

    public List<ColorCardsView.Seat> publicSeats() {
        return RoundViews.publicSeats(seats, round);
    }

    public boolean preparing() {
        return round.preparing();
    }

    public boolean paused() {
        return !round.isSettled() && round.paused();
    }

    public Optional<PublicTurn> publicTurn() {
        return RoundViews.turn(round);
    }

    public PublicPiles publicPiles() {
        return RoundViews.piles(round);
    }

    public ColorCardsView view(UUID viewer) {
        return RoundViews.forPlayer(id, seats, round, viewer);
    }

    public Optional<UUID> participant(int seat) {
        return Optional.ofNullable(seats.player(seat));
    }

    public void setManaged(int seat, boolean active) {
        seats.setManaged(seat, active);
    }

    /** 托管席仍按离线或暂离展示，只有策略入口可以读取它的手牌。 */
    public ColorCardsView computerView(UUID participant) {
        return RoundViews.forController(id, seats, round, participant);
    }

    /** 准备、过渡、无解自动动作都只由原时钟推进。 */
    public Optional<TurnWindow> computerWindow(int seat, UUID participant) {
        if (!seats.canAct(participant, seat, round.presence(seat))
                || round.paused() || round.automatic()) return Optional.empty();
        var delay = round.awaitingColor() ? ThinkTime.QUICK : ThinkTime.NORMAL;
        // 离线宽限可能缩短截止点，已用时间不能用标称时长减去剩余时间推算。
        return round.current().filter(w -> w.seat() == seat)
                .map(w -> new TurnWindow(w.number(), round.elapsedMillis(), round.remainingMillis(), delay));
    }

    public OptionalInt seatOf(UUID player) {
        return seats.seatOf(player);
    }

    public Optional<Presence> presence(int seat) {
        return seats.contains(seat) ? Optional.ofNullable(round.presence(seat)) : Optional.empty();
    }

    public boolean isVacant(int seat) {
        return seats.isVacant(seat);
    }

    public boolean tick() {
        return round.tick();
    }

    public TickResult tickWithEvents() {
        var events = new ArrayList<PublicAction.Event>();
        boolean advanced = round.collect(events, round::tick);
        return new TickResult(advanced, new PublicAction(events));
    }

    public boolean updatePresence(UUID player, Presence state) {
        return seats.clockwise().stream().anyMatch(seat -> seats.controls(player, seat)
                && round.updatePresence(seat, state));
    }

    public boolean resume(UUID player) {
        return seats.clockwise().stream().anyMatch(seat -> seats.controls(player, seat) && round.resumeBy(seat));
    }

    /** 在座参与者主动让出自己的席位，立刻撤销其操作权与私牌可见性。 */
    public boolean yieldSeat(UUID actor) {
        if (round.isSettled() || actor == null) return false;
        var seatOpt = seats.seatOf(actor);
        if (seatOpt.isEmpty()) return false;
        int seat = seatOpt.getAsInt();
        if (!round.seated(seat) || seats.computers().contains(seat)) return false;
        seats.vacate(seat);
        round.onSeatVacated(seat);
        return true;
    }

    /**
     * 检查候选人是否可接替指定席位。
     * 空席允许任意未跨席的候选人接手；离线席位仅在宿主确认同队权限（allowOfflineReplacement）后允许接替。
     * 在座或在线暂离（AWAY）席位绝不允许强行接替。
     */
    public boolean canTakeOver(int seat, UUID candidate, boolean allowOfflineReplacement) {
        if (round.isSettled() || !seats.contains(seat) || !seats.canBind(candidate, seat)) return false;
        if (seats.isVacant(seat)) return true;
        return allowOfflineReplacement && round.presence(seat) == Presence.OFFLINE;
    }

    /** 接替空席或离线席位：新操作者立即置为在座，旧操作者的权限与在途令牌立即失效。 */
    public boolean takeOverSeat(int seat, UUID newOperator, boolean allowOfflineReplacement) {
        if (!canTakeOver(seat, newOperator, allowOfflineReplacement)) return false;
        seats.assign(seat, newOperator);
        round.onSeatTakenOver(seat);
        return true;
    }

    public Reply play(UUID actor, Token token, List<String> ids) {
        return reply(round.play(actor, window(token), ids));
    }

    public ActionResult playWithEvents(UUID actor, Token token, List<String> ids) {
        return collectReply(() -> play(actor, token, ids));
    }

    public ActionResult chooseColorWithEvents(UUID actor, Token token, CardColor color) {
        return collectReply(() -> chooseColor(actor, token, color));
    }

    public ActionResult actWithEvents(UUID actor, Token token, Action action) {
        return collectReply(() -> act(actor, token, action));
    }

    private ActionResult collectReply(Supplier<Reply> operation) {
        var events = new ArrayList<PublicAction.Event>();
        var reply = round.collect(events, operation);
        return new ActionResult(reply, new PublicAction(events));
    }

    public Reply chooseColor(UUID actor, Token token, CardColor color) {
        return reply(round.chooseColor(actor, window(token), color));
    }

    /** 仅接收无参数动作。选牌和选色分别走带类型的入口。 */
    public Reply act(UUID actor, Token token, Action action) {
        var window = window(token);
        return reply(switch (action) {
            case DRAW -> round.draw(actor, window);
            case PASS_BONUS -> round.passBonus(actor, window);
            case ACCEPT_LIGHTNING -> round.acceptLightning(actor, window);
            case ACCEPT_PENALTY -> round.acceptPenalty(actor, window);
            case PASS_EMPTY -> round.passEmpty(actor, window);
            case CONFIRM_SKIP -> round.confirmSkip(actor, window);
            case KEEP, PLAY, CHOOSE_COLOR -> ColorCardsRound.Result.REJECTED;
        });
    }

    private static RoundDecisions.Window window(Token token) {
        return new RoundDecisions.Window(token.roundId(), token.number(), token.seat());
    }

    private static Reply reply(ColorCardsRound.Result result) {
        return new Reply(result != ColorCardsRound.Result.REJECTED, result == ColorCardsRound.Result.ANNOUNCE_ONE);
    }
}
