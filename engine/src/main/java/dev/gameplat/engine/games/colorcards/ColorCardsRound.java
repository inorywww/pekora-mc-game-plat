package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.RoundDecisions.Window;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import dev.gameplat.engine.games.colorcards.rules.SinglePlay;
import dev.gameplat.engine.games.colorcards.rules.TableColors;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.LongSupplier;

/** 单局的正常出牌入口。对局线程先校验整个请求，再一次性移牌和推进决策。 */
final class ColorCardsRound {
    enum Result { REJECTED, DRAW_CHOICE, KEPT, ACCEPTED, PASSED, PLAYED, ANNOUNCE_ONE, WON, EFFECT_PENDING }

    record PendingEffect(int seat, Card card) {
        boolean isWild() {
            return card.kind() == CardKind.WILD || card.kind() == CardKind.WILD_DRAW_FOUR;
        }
    }

    private final RoundRandom random;
    private final TurnOrder turns;
    private final CardZones zones;
    private final RoundDecisions decisions;
    private final Lightning lightning;
    private TableColors colors;
    private PendingEffect pending;
    private DrawPenalty penalty;
    private Card drawnChoice;
    private boolean stalemate;
    private OptionalInt winner = OptionalInt.empty();

    ColorCardsRound(UUID roundId, RoundSeats seats, RoundRandom random) {
        this(roundId, seats, random, DecisionTimeout.MONOTONIC_MILLIS);
    }

    ColorCardsRound(UUID roundId, RoundSeats seats, RoundRandom random, LongSupplier clockMillis) {
        this.random = random;
        turns = new TurnOrder(seats, random.firstSeat());
        RoundOpening opening = RoundOpening.deal(roundId, seats, random, clockMillis);
        zones = opening.zones();
        decisions = opening.decisions();
        lightning = new Lightning(zones, random);
        colors = opening.colors();
        penalty = opening.resolve(turns);
    }

    boolean updatePresence(int seat, Presence state) {
        return decisions.updatePresence(seat, state);
    }

    boolean resumeBy(int seat) {
        return decisions.resumeBy(seat);
    }

    boolean paused() {
        return decisions.paused();
    }

    boolean seated(int seat) {
        return decisions.seated(seat);
    }

    long remainingMillis() {
        return decisions.remainingMillis();
    }

    /** 服务端每次更新最多结算当前窗口一次。迟到请求即使早于本次更新抵达也会被拒绝。 */
    boolean tick() {
        var expired = decisions.takeExpired();
        if (expired.isEmpty()) return false;
        int seat = turns.current().seat();
        switch (expired.get()) {
            case NORMAL -> {
                if (zones.canDraw()) zones.draw(seat, 1);
                advance(false);
            }
            case KEEP -> {
                drawnChoice = null;
                advance(false);
            }
            case BONUS -> advance(false);
            case COLOR -> applyColor(random.timeoutColor(hand(seat)));
            case ORDINARY, UNDEFENDED_ORDINARY -> applyPenalty(seat);
            case LIGHTNING, UNDEFENDED_LIGHTNING -> applyLightning(seat);
        }
        return true;
    }

    boolean canDraw() {
        return current().isPresent() && pending == null && response() == PenaltyResponse.NONE
                && drawnChoice == null && !turns.bonus() && zones.canDraw();
    }

    Result draw(UUID actor, Window request) {
        if (!canDraw()) return Result.REJECTED;
        if (decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) return Result.REJECTED;

        int seat = request.seat();
        Card drawn = zones.draw(seat, 1).get(0);
        if (!SinglePlay.matches(top(), colors, drawn, zones.lightning().isPresent())) {
            advance(false);
            return Result.KEPT;
        }
        // 同一席位的新决策也要换序号，避免摸牌前发出的操作误入摸后选择。
        drawnChoice = drawn;
        decisions.open(seat, DecisionTimeout.KEEP);
        return Result.DRAW_CHOICE;
    }

    Result keep(UUID actor, Window request) {
        if (drawnChoice == null || decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) {
            return Result.REJECTED;
        }
        drawnChoice = null;
        advance(false);
        return Result.KEPT;
    }

    Optional<Card> drawnChoice() {
        return Optional.ofNullable(drawnChoice);
    }

    Result play(UUID actor, Window request, List<String> ids) {
        if (stalemate || winner.isPresent() || pending != null) return Result.REJECTED;
        Optional<List<Card>> accepted = decisions.tryAccept(actor, request, ids,
                cards -> legalPlay(request.seat(), cards));
        if (accepted.isEmpty()) return Result.REJECTED;

        drawnChoice = null;
        int seat = request.seat();
        List<Card> cards = accepted.get();
        int before = hand(seat).size();
        zones.beginPlay(seat, cards);
        Card last = cards.get(cards.size() - 1);
        if (lightning.hit()) {
            // 防御闪电不替换桌面顶牌，也不影响同回合的普通惩罚。
            zones.discard(last);
            lightning.expire();
            Result result = finishHandChange(seat, before);
            if (result != Result.WON) resumeTurn();
            return result;
        }
        // 非收尾的闪电仍在结算区，后续放到场上，不能同时成为弃牌堆顶。
        if (last.kind() != CardKind.LIGHTNING || before == cards.size()) {
            cards.forEach(zones::settleOnTop);
        }
        if (last.color() != CardColor.NONE || last.kind() == CardKind.SHIELD) {
            colors = penalty.active() ? colors.afterDefense(last) : colors.afterPlay(last);
        }
        // 清空和附带弃牌只算一次操作，避免中途报单后又立即获胜。
        if (last.kind() == CardKind.CLEAR_COLOR) zones.discardNumbers(seat, last.color());

        // 必须先判断整手出完，最后一张万能牌无需选色，攻击也不再传给下家。
        Result result = finishHandChange(seat, before);
        if (result == Result.WON) return result;
        return resolvePlay(seat, last, result);
    }

    private boolean legalPlay(int seat, List<Card> cards) {
        if (response() != PenaltyResponse.NONE) {
            return cards.size() == 1 && responseCards(seat).contains(cards.get(0));
        }
        if (turns.bonus() && cards.size() != 1) return false;
        if (drawnChoice != null && !cards.equals(List.of(drawnChoice))) return false;
        return PlaySelection.evaluate(top(), colors, zones.lightning().isPresent(),
                hand(seat), cards).canSubmit();
    }

    private Result resolvePlay(int seat, Card last, Result result) {
        switch (last.kind()) {
            case REVERSE -> {
                turns.reverse();
                // 防御反转只改变方向并传回惩罚，双人奖励仅限主动出牌。
                if (!penalty.active() && turns.grantBonus()) decisions.open(seat, DecisionTimeout.BONUS);
                else advance(false);
            }
            case DRAW_TWO -> startAttack(last.kind());
            // 防御跳过消耗自己的回合，不能再越过下一位响应者。
            case SKIP -> advance(!penalty.active());
            case SHIELD -> {
                penalty = DrawPenalty.NONE;
                advance(false);
            }
            case NUMBER, CLEAR_COLOR -> advance(false);
            case LIGHTNING -> {
                colors = colors.afterPlay(last);
                lightning.place(last);
                advance(false);
            }
            case WILD, WILD_DRAW_FOUR -> {
                pending = new PendingEffect(seat, last);
                decisions.open(seat, DecisionTimeout.COLOR);
                return result == Result.ANNOUNCE_ONE ? result : Result.EFFECT_PENDING;
            }
        }
        return (lightning.hit() || penalty.active()) && result != Result.ANNOUNCE_ONE ? Result.EFFECT_PENDING : result;
    }

    boolean awaitingColor() {
        return pending != null && pending.isWild() && decisions.current().isPresent();
    }

    Result chooseColor(UUID actor, Window request, CardColor choice) {
        if (!awaitingColor() || choice == null || choice == CardColor.NONE) {
            return Result.REJECTED;
        }
        if (decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) return Result.REJECTED;

        return applyColor(choice);
    }

    private Result applyColor(CardColor choice) {
        colors = colors.afterChoice(pending.card(), choice);
        CardKind kind = pending.card().kind();
        pending = null;
        // 选色前仍是出牌者的决策，选定后才向下家交付整笔攻击。
        if (kind == CardKind.WILD_DRAW_FOUR) {
            startAttack(kind);
            return Result.EFFECT_PENDING;
        }
        advance(false);
        return Result.PLAYED;
    }

    private void startAttack(CardKind kind) {
        penalty = penalty.add(kind);
        advance(false);
    }

    int penaltyAmount() {
        return penalty.amount();
    }

    PenaltyResponse response() {
        // 叠加摸四时须先由出牌者选色，不能提前接受上一笔惩罚。
        if (pending != null || stalemate || winner.isPresent()) return PenaltyResponse.NONE;
        return PenaltyResponse.next(lightning.hit(), penalty);
    }

    List<Card> responseCards(int seat) {
        if (seat != turns.current().seat() || response() == PenaltyResponse.NONE) return List.of();
        // 不缓存候选牌，闪电罚摸或消耗护盾后以最新手牌重新判断。
        return response().candidates(hand(seat), penalty, colors);
    }

    Result acceptPenalty(UUID actor, Window request) {
        if (response() != PenaltyResponse.ORDINARY) return Result.REJECTED;
        if (decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) return Result.REJECTED;

        applyPenalty(request.seat());
        return Result.ACCEPTED;
    }

    private void applyPenalty(int seat) {
        // 一次完成跨牌堆补摸，余牌不足也免除剩余惩罚，不开启摸后选择。
        zones.draw(seat, penalty.amount());
        penalty = DrawPenalty.NONE;
        advance(false);
    }

    Result passBonus(UUID actor, Window request) {
        if (!bonusAvailable() || decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) {
            return Result.REJECTED;
        }
        advance(false);
        return Result.PASSED;
    }

    int lightningPower() {
        return lightning.power();
    }

    boolean awaitingLightning() {
        return response() == PenaltyResponse.LIGHTNING;
    }

    Result acceptLightning(UUID actor, Window request) {
        if (!awaitingLightning() || decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) {
            return Result.REJECTED;
        }
        applyLightning(request.seat());
        return Result.ACCEPTED;
    }

    private void applyLightning(int seat) {
        lightning.accept(seat);
        resumeTurn();
    }

    private void advance(boolean skipNext) {
        turns.advance(skipNext);
        checkLightning();
        resumeTurn();
    }

    private void checkLightning() {
        lightning.check(colors.lightning());
    }

    private boolean canAct(int seat) {
        // 所有组合的首张都必须能单出，因此无需枚举组合。
        return zones.canDraw() || hand(seat).stream().anyMatch(card ->
                SinglePlay.matches(top(), colors, card, zones.lightning().isPresent()));
    }

    // 当前席位已判定过闪电，仅为自动推进到的新席位判定。
    private void resumeTurn() {
        if (turns.seekDecision(() -> response() != PenaltyResponse.NONE, this::canAct, this::checkLightning)) {
            int seat = turns.current().seat();
            decisions.open(seat, DecisionTimeout.forResponse(response(), !responseCards(seat).isEmpty()));
        } else {
            stalemate = true;
        }
    }

    boolean stalemate() {
        return stalemate;
    }

    boolean bonusAvailable() {
        return pending == null && turns.bonus() && decisions.current().isPresent();
    }

    boolean clockwise() {
        return turns.clockwise();
    }

    TurnOrder.Turn turn() {
        return turns.current();
    }

    private Result finishHandChange(int seat, int before) {
        int remaining = hand(seat).size();
        if (remaining == 0) {
            winner = OptionalInt.of(seat);
            penalty = DrawPenalty.NONE;
            pending = null;
            return Result.WON;
        }
        return before >= 2 && remaining == 1 ? Result.ANNOUNCE_ONE : Result.PLAYED;
    }

    Optional<Window> current() {
        return decisions.current();
    }

    Optional<PendingEffect> pendingEffect() {
        return Optional.ofNullable(pending);
    }

    OptionalInt winner() {
        return winner;
    }

    Card top() {
        return zones.top().orElseThrow();
    }

    TableColors colors() {
        return colors;
    }

    int handSize(int seat) {
        return zones.handSize(seat);
    }

    int stockSize() {
        return zones.stockSize();
    }

    List<Card> hand(int seat) {
        return zones.hand(seat);
    }

    void verifyOwnership() {
        zones.verifyOwnership();
    }
}
