package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.rules.SinglePlay;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.PendingWheel;

import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** 一局只有一个状态对象。牌区、决策和随机流在恢复时一并重建，后续操作始终复用。 */
final class RoundState {
    record PendingEffect(int seat, Card card) {
        boolean isWild() {
            return card.kind() == CardKind.WILD || card.kind() == CardKind.WILD_DRAW_FOUR;
        }
    }

    final RoundRandom random;
    final TurnOrder turns;
    private final DrawObserver draws;
    private static final Consumer<PublicAction.Event> IGNORE = event -> {};
    private Consumer<PublicAction.Event> eventSink = IGNORE;
    final CardZones zones;
    final RoundDecisions decisions;
    final Lightning lightning;
    private TableColors colors;
    private PendingEffect pending;
    PendingWheel wheel;
    private DrawPenalty penalty;
    private boolean stalemate;
    private OptionalInt winner = OptionalInt.empty();

    RoundState(UUID roundId, RoundSeats seats, RoundRandom random, LongSupplier clockMillis,
               DrawObserver draws) {
        this.draws = draws;
        this.random = random;
        turns = new TurnOrder(seats, random.firstSeat());
        RoundOpening opening = RoundOpening.deal(roundId, seats, random, clockMillis);
        zones = opening.zones();
        decisions = opening.decisions();
        lightning = new Lightning(zones, random);
        colors = opening.colors();
        // 先固定牌序与首牌；首次推进由服务端 tick 驱动，不能在发牌期间替先手摸牌。
        penalty = DrawPenalty.NONE;
        decisions.open(opening.firstSeat(), DecisionTimeout.PREPARING);
    }

    RoundState(RoundRandom random, TurnOrder turns, CardZones zones, RoundDecisions decisions,
               Lightning lightning, TableColors colors, PendingEffect pending, DrawPenalty penalty,
               boolean stalemate, OptionalInt winner) {
        this.random = random;
        this.draws = DrawObserver.NONE;
        this.turns = turns;
        this.zones = zones;
        this.decisions = decisions;
        this.lightning = lightning;
        this.colors = colors;
        this.pending = pending;
        this.penalty = penalty;
        this.stalemate = stalemate;
        this.winner = winner;
    }

    TableColors colors() {
        return colors;
    }

    DrawPenalty penalty() {
        return penalty;
    }

    PendingEffect pending() {
        return pending;
    }

    OptionalInt winner() {
        return winner;
    }

    boolean stalemate() {
        return stalemate;
    }

    void resolveOpening() {
        penalty = RoundOpening.resolve(top().kind(), turns);
    }

    void applyFace(Card card) {
        colors = penalty.active() ? colors.afterDefense(card) : colors.afterPlay(card);
    }

    void placeLightning(Card card) {
        colors = colors.afterPlay(card);
        lightning.place(card);
    }

    void awaitColor(int seat, Card card) {
        pending = new PendingEffect(seat, card);
        decisions.open(seat, DecisionTimeout.COLOR);
    }

    CardKind chooseColor(CardColor choice) {
        colors = colors.afterChoice(pending.card(), choice);
        emit(new CardEffect.ColorChosen(pending.seat(), choice));
        CardKind kind = pending.card().kind();
        pending = null;
        return kind;
    }

    void addPenalty(CardKind kind) {
        penalty = penalty.add(kind);
    }

    void clearPenalty() {
        penalty = DrawPenalty.NONE;
    }

    void declareStalemate() {
        stalemate = true;
    }

    void declareWinner(int seat) {
        winner = OptionalInt.of(seat);
        clearPenalty();
        pending = null;
    }

    void clearUnchosenColor() {
        colors = new TableColors(CardColor.NONE, colors.lightning());
    }

    boolean isSettled() {
        return stalemate || winner.isPresent();
    }

    int drawCards(int seat, int count, DrawObserver.Cause cause) {
        int received = zones.draw(seat, count, eventSink).size();
        draws.received(cause, received, zones.handSize(seat));
        return received;
    }

    void emit(PublicAction.Event event) {
        eventSink.accept(event);
    }

    // 单线程内只在本次操作期间采集。连续自动摸牌共享同一顺序，异常退出也不保留上次列表。
    <T> T collect(List<PublicAction.Event> events, Supplier<T> operation) {
        if (eventSink != IGNORE) throw new IllegalStateException("Nested action collection");
        boolean settledBefore = isSettled();
        eventSink = events::add;
        try {
            T result = operation.get();
            // 只记录首次进入终局的边界，读档、过期请求和后续 tick 都不重播。
            if (!settledBefore && isSettled()) eventSink.accept(new PublicAction.RoundEnded(winner));
            return result;
        } finally {
            eventSink = IGNORE;
        }
    }

    PenaltyResponse response() {
        // 叠加摸四时须先由出牌者选色，不能提前接受上一笔惩罚。
        if (pending != null || stalemate || winner.isPresent()) return PenaltyResponse.NONE;
        return PenaltyResponse.next(lightning.hit(), penalty);
    }

    PenaltyResponse.Options responseOptions() {
        var source = response();
        if (source == PenaltyResponse.NONE) return PenaltyResponse.Options.NONE;
        // 不跨操作缓存。闪电罚摸或消耗护盾后，普通反制必须按更新后的手牌判断。
        return source.options(hand(turns.current().seat()), penalty, colors);
    }

    boolean hasPlay(int seat) {
        // 所有组合的首张都必须能单出，因此无需枚举组合。
        return hand(seat).stream().anyMatch(card ->
                SinglePlay.matches(top(), colors, card, zones.lightning().isPresent()));
    }

    Card top() {
        return zones.top().orElseThrow();
    }

    List<Card> hand(int seat) {
        return zones.hand(seat);
    }
}
