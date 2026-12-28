package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.RoundDecisions.Window;
import dev.gameplat.engine.games.colorcards.RoundState.PendingEffect;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** 单局的正常出牌入口。对局线程先校验整个请求，再一次性移牌和推进决策。 */
final class ColorCardsRound {
    enum Result { REJECTED, KEPT, ACCEPTED, PASSED, PLAYED, ANNOUNCE_ONE, WON, EFFECT_PENDING }

    record Restored(UUID roundId, RoundSeats seats, ColorCardsRound round) {}

    private final RoundState state;
    private final TurnProgression flow;
    private final RoundEffects effects;

    ColorCardsRound(UUID roundId, RoundSeats seats, RoundRandom random) {
        this(roundId, seats, random, DecisionTimeout.MONOTONIC_MILLIS);
    }

    ColorCardsRound(UUID roundId, RoundSeats seats, RoundRandom random, LongSupplier clockMillis) {
        this(roundId, seats, random, clockMillis, DrawObserver.NONE);
    }

    ColorCardsRound(UUID roundId, RoundSeats seats, RoundRandom random, LongSupplier clockMillis,
                    DrawObserver draws) {
        this(new RoundState(roundId, seats, random, clockMillis, draws));
    }

    private ColorCardsRound(RoundState state) {
        this.state = state;
        flow = new TurnProgression(state);
        effects = new RoundEffects(state, flow);
    }

    static Restored restore(ColorCardsSave save, LongSupplier clockMillis) throws SnapshotException {
        return restore(save, clockMillis, Set.of());
    }

    static Restored restore(ColorCardsSave save, LongSupplier clockMillis, Set<Integer> computers)
            throws SnapshotException {
        var loaded = RoundPersistence.restore(save, clockMillis, computers);
        return new Restored(save.roundId(), loaded.seats(), new ColorCardsRound(loaded.state()));
    }

    ColorCardsSave exportSave(UUID roundId, RoundSeats seats) {
        return RoundPersistence.exportSave(state, roundId, seats);
    }

    boolean isSettled() {
        return state.isSettled();
    }

    Presence presence(int seat) {
        return state.decisions.presence(seat);
    }

    void onSeatVacated(int seat) {
        state.decisions.onSeatVacated(seat);
    }

    void onSeatTakenOver(int seat) {
        state.decisions.onSeatTakenOver(seat);
    }

    boolean updatePresence(int seat, Presence presence) {
        return state.decisions.updatePresence(seat, presence);
    }

    boolean resumeBy(int seat) {
        return state.decisions.resumeBy(seat);
    }

    long publicRemainingMillis() {
        return state.decisions.publicRemainingMillis();
    }

    boolean automatic() {
        return state.decisions.automatic();
    }

    int transitionMillis() {
        return state.decisions.transitionMillis();
    }

    Optional<PublicWheel> publicWheel() {
        var wheel = state.wheel;
        if (wheel == null) return Optional.empty();
        Stage stage = switch (state.decisions.currentTimeout().orElseThrow()) {
            case WHEEL_SPIN -> Stage.SPIN;
            case WHEEL_BRAKE -> Stage.BRAKE;
            case WHEEL_DEAL -> Stage.DEAL;
            case WHEEL_PASS -> Stage.PASS;
            case WHEEL_SODA -> Stage.SODA;
            default -> throw new IllegalStateException("Missing wheel transition");
        };
        var turn = state.turns.current();
        boolean passed = stage == Stage.PASS || stage == Stage.SODA;
        int source = passed ? state.turns.previousSeat() : turn.seat();
        long id = passed ? turn.number() - 1 : turn.number();
        // 快转期隐藏格号。减速时各端需要同一目标角度，停针后才发牌和显示结果。
        int sector = stage == Stage.SPIN ? -1 : wheel.sector();
        int elapsed = stage.durationMillis() - Math.toIntExact(remainingMillis());
        return Optional.of(new PublicWheel(id, source, wheel.target(), stage, elapsed,
                sector, wheel.power(), wheel.rolled()));
    }

    boolean transitioning() {
        return state.decisions.transitioning();
    }

    boolean preparing() {
        return state.decisions.preparing();
    }

    boolean paused() {
        return state.decisions.paused();
    }

    boolean seated(int seat) {
        return state.decisions.seated(seat);
    }

    PublicTimer publicTimer() {
        return state.decisions.publicTimer();
    }

    long remainingMillis() {
        return state.decisions.remainingMillis();
    }

    long elapsedMillis() {
        return state.decisions.elapsedMillis();
    }

    /** 服务端每次更新最多结算当前窗口一次。迟到请求即使早于本次更新抵达也会被拒绝。 */
    boolean tick() {
        var expired = state.decisions.takeExpired();
        if (expired.isEmpty()) return false;
        int seat = state.turns.current().seat();
        switch (expired.get()) {
            case WHEEL_SPIN -> flow.brakeWheel();
            case WHEEL_BRAKE -> flow.stopWheel();
            case WHEEL_DEAL -> flow.afterWheelDraw();
            case WHEEL_PASS -> flow.resolveWheelSoda();
            case WHEEL_SODA -> flow.finishWheel();
            case ADVANCE, AUTO_SKIP -> flow.advance(false);
            case RESUME_TURN, AFTER_EFFECT -> flow.resumeTurn(state.decisions.blocked());
            case BLOCKED -> flow.afterBlocked(state.decisions.blocked());
            case PREPARING -> {
                // 从已保存的首牌恢复效果。迟到的 tick 也从此刻起给足首个决策的完整时限。
                state.resolveOpening();
                flow.resumeTurn(0);
            }
            case NORMAL -> {
                if (state.zones.canDraw()) {
                    flow.draw(seat, DrawObserver.Cause.TIMEOUT);
                } else {
                    // 有牌可出但超时，只展示「过」，不能将本席计入连续无解。
                    state.emit(new CardEffect.TurnPassed(seat, false));
                    flow.advance(false);
                }
            }
            case AUTO_NORMAL -> {
                if (state.zones.canDraw()) flow.draw(seat, DrawObserver.Cause.FORCED);
                else flow.passEmpty(seat);
            }
            case KEEP, UNDEFENDED_ORDINARY, UNDEFENDED_LIGHTNING ->
                    throw new IllegalStateException("Legacy decision must be migrated on restore");
            case BONUS, AUTO_BONUS -> flow.passBonus(seat);
            case COLOR -> effects.applyColor(state.random.timeoutColor(hand(seat)));
            case ORDINARY, AUTO_ORDINARY -> flow.applyPenalty(seat);
            case LIGHTNING, AUTO_LIGHTNING -> flow.applyLightning(seat);
        }
        return true;
    }

    boolean canDraw() {
        return current().isPresent() && !confirmingSkip() && state.pending() == null && response() == PenaltyResponse.NONE
                && !state.turns.bonus() && state.zones.canDraw();
    }

    Result draw(UUID actor, Window request) {
        if (!canDraw()) return Result.REJECTED;
        var cause = automatic() ? DrawObserver.Cause.FORCED : DrawObserver.Cause.VOLUNTARY;
        if (state.decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) return Result.REJECTED;

        flow.draw(request.seat(), cause);
        return Result.KEPT;
    }

    // 旧档 KEEP 已在读档阶段迁移，运行期不再存在摸后保留窗口。
    Result keep(UUID actor, Window request) {
        return Result.REJECTED;
    }

    <T> T collect(List<PublicAction.Event> events, Supplier<T> operation) {
        return state.collect(events, operation);
    }

    Result play(UUID actor, Window request, List<String> ids) {
        if (state.isSettled() || state.pending() != null || confirmingSkip()) return Result.REJECTED;
        Optional<List<Card>> accepted = state.decisions.tryAccept(actor, request, ids,
                cards -> legalPlay(request.seat(), cards));
        if (accepted.isEmpty()) return Result.REJECTED;

        return effects.play(request.seat(), accepted.get());
    }

    private boolean legalPlay(int seat, List<Card> cards) {
        if (response() != PenaltyResponse.NONE) {
            return cards.size() == 1 && responseCards(seat).contains(cards.get(0));
        }
        if (state.turns.bonus() && cards.size() != 1) return false;
        return PlaySelection.evaluate(top(), state.colors(), state.zones.lightning().isPresent(),
                hand(seat), cards).canSubmit();
    }

    boolean awaitingColor() {
        return state.pending() != null && state.pending().isWild() && state.decisions.current().isPresent();
    }

    Result chooseColor(UUID actor, Window request, CardColor choice) {
        if (!awaitingColor() || choice == null || choice == CardColor.NONE) {
            return Result.REJECTED;
        }
        if (state.decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) return Result.REJECTED;

        return effects.applyColor(choice);
    }

    int penaltyAmount() {
        return state.penalty().amount();
    }

    PenaltyResponse response() {
        return state.response();
    }

    List<Card> responseCards(int seat) {
        return seat == state.turns.current().seat() ? state.responseOptions().cards() : List.of();
    }

    Result acceptPenalty(UUID actor, Window request) {
        if (response() != PenaltyResponse.ORDINARY) return Result.REJECTED;
        if (state.decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) return Result.REJECTED;

        flow.applyPenalty(request.seat());
        return Result.ACCEPTED;
    }

    Result passBonus(UUID actor, Window request) {
        if (!bonusAvailable() || state.decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) {
            return Result.REJECTED;
        }
        flow.passBonus(request.seat());
        return Result.PASSED;
    }

    boolean confirmingSkip() {
        return state.decisions.currentTimeout().orElse(null) == DecisionTimeout.AUTO_SKIP;
    }

    Result confirmSkip(UUID actor, Window request) {
        if (!confirmingSkip() || state.decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) {
            return Result.REJECTED;
        }
        // 跳过已在窗口开头生效。只推进席位，不重复盖章或计入无牌僵局。
        flow.advance(false);
        return Result.PASSED;
    }

    Result passEmpty(UUID actor, Window request) {
        if (!automatic() || state.decisions.currentTimeout().orElseThrow() != DecisionTimeout.AUTO_NORMAL
                || state.zones.canDraw() || state.decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) {
            return Result.REJECTED;
        }
        flow.passEmpty(request.seat());
        return Result.PASSED;
    }

    int lightningPower() {
        return state.lightning.power();
    }

    boolean awaitingLightning() {
        return response() == PenaltyResponse.LIGHTNING;
    }

    Result acceptLightning(UUID actor, Window request) {
        if (!awaitingLightning() || state.decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) {
            return Result.REJECTED;
        }
        flow.applyLightning(request.seat());
        return Result.ACCEPTED;
    }

    boolean stalemate() {
        return state.stalemate();
    }

    boolean bonusAvailable() {
        return state.pending() == null && state.turns.bonus() && state.decisions.current().isPresent();
    }

    boolean clockwise() {
        return state.turns.clockwise();
    }

    TurnOrder.Turn turn() {
        return state.turns.current();
    }

    Optional<Window> current() {
        return state.decisions.current();
    }

    Optional<PendingEffect> pendingEffect() {
        return Optional.ofNullable(state.pending());
    }

    OptionalInt winner() {
        return state.winner();
    }

    Card top() {
        return state.top();
    }

    TableColors colors() {
        return state.colors();
    }

    int handSize(int seat) {
        return state.zones.handSize(seat);
    }

    int discardPileSize() {
        return state.zones.discardPileSize();
    }

    int stockSize() {
        return state.zones.stockSize();
    }

    List<Card> hand(int seat) {
        return state.hand(seat);
    }

    void verifyOwnership() {
        state.zones.verifyOwnership();
    }
}
