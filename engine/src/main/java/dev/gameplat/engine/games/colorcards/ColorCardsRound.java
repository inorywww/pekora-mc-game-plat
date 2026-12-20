package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.CardEffect.ShieldUse;
import dev.gameplat.engine.games.colorcards.RoundDecisions.Window;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import dev.gameplat.engine.games.colorcards.rules.SinglePlay;
import dev.gameplat.engine.games.colorcards.rules.TableColors;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** 单局的正常出牌入口。对局线程先校验整个请求，再一次性移牌和推进决策。 */
final class ColorCardsRound {
    enum Result { REJECTED, KEPT, ACCEPTED, PASSED, PLAYED, ANNOUNCE_ONE, WON, EFFECT_PENDING }

    record PendingEffect(int seat, Card card) {
        boolean isWild() {
            return card.kind() == CardKind.WILD || card.kind() == CardKind.WILD_DRAW_FOUR;
        }
    }

    record Restored(UUID roundId, RoundSeats seats, ColorCardsRound round) {}

    private final RoundRandom random;
    private final TurnOrder turns;
    private final DrawObserver draws;
    private static final Consumer<PublicAction.Event> IGNORE = event -> {};
    private Consumer<PublicAction.Event> emit = IGNORE;
    private final CardZones zones;
    private final RoundDecisions decisions;
    private final Lightning lightning;
    private TableColors colors;
    private PendingEffect pending;
    private DrawPenalty penalty;
    private boolean stalemate;
    private OptionalInt winner = OptionalInt.empty();

    ColorCardsRound(UUID roundId, RoundSeats seats, RoundRandom random) {
        this(roundId, seats, random, DecisionTimeout.MONOTONIC_MILLIS);
    }

    ColorCardsRound(UUID roundId, RoundSeats seats, RoundRandom random, LongSupplier clockMillis) {
        this(roundId, seats, random, clockMillis, DrawObserver.NONE);
    }

    ColorCardsRound(UUID roundId, RoundSeats seats, RoundRandom random, LongSupplier clockMillis,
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

    private ColorCardsRound(RoundRandom random, TurnOrder turns, CardZones zones, RoundDecisions decisions,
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

    static Restored restore(ColorCardsSave save, LongSupplier clockMillis) throws SnapshotException {
        if (save == null) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Snapshot is null");
        }
        if (save.formatVersion() != ColorCardsSave.FORMAT_VERSION) {
            throw new SnapshotException(SnapshotException.Reason.UNSUPPORTED_VERSION,
                    "Unsupported snapshot format version: " + save.formatVersion());
        }
        if (save.roundId() == null) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Missing roundId");
        }

        Map<String, Card> index = new HashMap<>();
        for (Card card : StandardDeck.cards()) index.put(card.id(), card);

        List<Integer> clockwise = new ArrayList<>(save.seats().size());
        Map<Integer, UUID> operators = new HashMap<>();
        Map<Integer, List<Card>> hands = new HashMap<>();
        for (var seatState : save.seats()) {
            if (seatState == null) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Null seat state");
            }
            clockwise.add(seatState.seat());
            operators.put(seatState.seat(), seatState.operator().orElse(null));
            List<Card> hand = new ArrayList<>(seatState.hand().size());
            for (String cardId : seatState.hand()) hand.add(resolveCard(index, cardId));
            hands.put(seatState.seat(), hand);
        }
        RoundSeats seats = RoundSeats.restore(clockwise, operators, save.seatHistory());
        RoundRandom random = RoundRandom.restored(seats.clockwise(),
                save.shuffleSeed(), save.lightningSeed(), save.colorChoiceSeed());

        List<Card> stock = new ArrayList<>(save.stock().size());
        for (String cardId : save.stock()) stock.add(resolveCard(index, cardId));
        List<Card> discards = new ArrayList<>(save.discards().size());
        for (String cardId : save.discards()) discards.add(resolveCard(index, cardId));
        Card top = resolveCard(index, save.topCard());
        Card lightningCard = null;
        if (save.lightningCard().isPresent()) {
            lightningCard = resolveCard(index, save.lightningCard().get());
            if (lightningCard.kind() != CardKind.LIGHTNING) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                        "Lightning slot holds non-lightning card: " + lightningCard.id());
            }
        }
        CardZones zones = CardZones.restore(random, hands, stock, discards, top, lightningCard);

        TableColors colors;
        DrawPenalty penalty;
        try {
            colors = new TableColors(save.currentColor(), save.lightningColor());
            penalty = new DrawPenalty(save.penaltyAmount());
        } catch (RuntimeException ex) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, ex.getMessage());
        }

        TurnOrder turns = TurnOrder.restore(seats, save.turnNumber(), save.actingSeat(),
                save.turnSkipped(), save.clockwise(), save.bonus());
        Lightning lightning = Lightning.restore(zones, random, save.lightningPower(), save.lightningHit());

        PendingEffect pending = null;
        if (save.pendingWild().isPresent()) {
            var pw = save.pendingWild().get();
            Card card = resolveCard(index, pw.cardId());
            if ((card.kind() != CardKind.WILD && card.kind() != CardKind.WILD_DRAW_FOUR)
                    || pw.seat() != save.actingSeat() || !card.equals(top)) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                        "Inconsistent pending wild effect: " + pw);
            }
            pending = new PendingEffect(pw.seat(), card);
        }

        boolean hasDrawnChoice = save.drawnChoice().isPresent();
        if (hasDrawnChoice) {
            Card drawn = resolveCard(index, save.drawnChoice().get());
            // 旧版只有刚摸到的牌可以单出时才会开启 KEEP。
            if (!zones.hand(save.actingSeat()).contains(drawn)
                    || !SinglePlay.matches(top, colors, drawn, zones.lightning().isPresent())) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                        "Invalid drawn choice card: " + drawn.id());
            }
        }

        boolean stalemate = save.stalemate();
        OptionalInt winner = save.winner();
        if (stalemate && winner.isPresent()) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Cannot be both stalemate and winner");
        }
        if (winner.isPresent()) {
            int winSeat = winner.getAsInt();
            if (!seats.contains(winSeat) || zones.handSize(winSeat) != 0) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Invalid winner seat: " + winSeat);
            }
        }
        boolean settled = stalemate || winner.isPresent();
        if (settled && (hasDrawnChoice || pending != null)) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Settled round cannot carry pending wild or drawn choice");
        }
        if (!settled && save.openDecision().isPresent() && save.openDecision().get().seat() != save.actingSeat()) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Open decision seat does not match acting seat");
        }
        RoundDecisions decisions = RoundDecisions.restore(save.roundId(), seats, zones, clockMillis,
                save.decisionSequence(), save.openDecision(), settled);

        ColorCardsRound round = new ColorCardsRound(random, turns, zones, decisions, lightning, colors,
                pending, penalty, stalemate, winner);
        if (!settled) {
            DecisionTimeout openKind = decisions.currentTimeout().orElseThrow(() ->
                    new SnapshotException(SnapshotException.Reason.CORRUPTED, "Active round missing decision timeout"));
            round.validateOpenState(openKind, hasDrawnChoice);
            round.migrateLegacyDecision(openKind);
        }
        return new Restored(save.roundId(), seats, round);
    }

    private void validateOpenState(DecisionTimeout openKind, boolean hasDrawnChoice)
            throws SnapshotException {
        if (hasDrawnChoice != (openKind == DecisionTimeout.KEEP)) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Inconsistent drawnChoice with timeout kind: " + openKind.key);
        }
        PenaltyResponse expectedResponse = response();
        // 恢复和正常开窗共用反制候选规则，避免有牌可防时误用无反制短时限。
        if (expectedResponse != PenaltyResponse.NONE && openKind != responseTimeout()) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Penalty window conflicts with available defenses");
        }
        boolean valid = switch (openKind) {
            case PREPARING -> turns.current().number() == 1 && turns.clockwise() && !turns.bonus()
                    && !turns.current().skipped() && pending == null && !penalty.active()
                    && lightning.power() == 0 && top().color() != CardColor.NONE
                    && colors.equals(TableColors.opening(top())) && zones.discardPileSize() == 1
                    && random.seats().stream().allMatch(seat -> zones.handSize(seat) == RoundOpening.HAND_SIZE);
            case KEEP, NORMAL -> pending == null && !turns.bonus() && !turns.current().skipped()
                    && expectedResponse == PenaltyResponse.NONE;
            case BONUS -> pending == null && turns.bonus() && !turns.current().skipped()
                    && expectedResponse == PenaltyResponse.NONE;
            case COLOR -> pending != null && !turns.current().skipped() && !lightning.hit();
            case ORDINARY, UNDEFENDED_ORDINARY -> pending == null && !turns.bonus()
                    && !turns.current().skipped() && expectedResponse == PenaltyResponse.ORDINARY;
            case LIGHTNING, UNDEFENDED_LIGHTNING -> pending == null && !turns.bonus()
                    && expectedResponse == PenaltyResponse.LIGHTNING;
        };
        if (!valid) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Open decision " + openKind.key + " conflicts with round state");
        }
    }

    private void migrateLegacyDecision(DecisionTimeout openKind) {
        int seat = turns.current().seat();
        switch (openKind) {
            case KEEP -> {
                // 旧版摸后选择已将牌放入手牌，按新规直接保留并推进一次，不重复摸牌。
                decisions.clearForMigration();
                advance(false);
            }
            case NORMAL -> {
                if (!hasPlay(seat)) {
                    // 旧版无合法牌时曾停在普通窗口等待手动摸牌，按新规自动摸牌并推进。
                    decisions.clearForMigration();
                    resumeTurn();
                }
            }
            case BONUS -> {
                if (!hasPlay(seat)) {
                    // 旧版双人反转奖励无合法单牌时曾停在 10 秒窗口，按新规自动放弃且不摸牌。
                    decisions.clearForMigration();
                    advance(false);
                }
            }
            case PREPARING, COLOR, ORDINARY, UNDEFENDED_ORDINARY, LIGHTNING, UNDEFENDED_LIGHTNING -> {}
        }
    }

    private static Card resolveCard(Map<String, Card> index, String id) throws SnapshotException {
        if (id == null) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Null card ID");
        }
        Card card = index.get(id);
        if (card == null) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Unknown card ID: " + id);
        }
        return card;
    }

    ColorCardsSave exportSave(UUID roundId, RoundSeats seats) {
        List<ColorCardsSave.SeatState> seatStates = seats.clockwise().stream()
                .map(seat -> new ColorCardsSave.SeatState(seat, Optional.ofNullable(seats.player(seat)),
                        zones.hand(seat).stream().map(Card::id).toList()))
                .toList();
        return new ColorCardsSave(
                ColorCardsSave.FORMAT_VERSION,
                roundId,
                seatStates,
                seats.boundHistory(),
                zones.stock().stream().map(Card::id).toList(),
                zones.discards().stream().map(Card::id).toList(),
                top().id(),
                zones.lightning().map(Card::id),
                colors.current(),
                colors.lightning(),
                turns.current().number(),
                turns.current().seat(),
                turns.current().skipped(),
                turns.clockwise(),
                turns.bonus(),
                penalty.amount(),
                lightning.power(),
                lightning.hit(),
                pending == null ? Optional.empty()
                        : Optional.of(new ColorCardsSave.PendingWild(pending.seat(), pending.card().id())),
                Optional.empty(),
                decisions.sequence(),
                decisions.exportOpenDecision(),
                random.shuffleSeed(),
                random.lightningSeed(),
                random.colorChoiceSeed(),
                stalemate,
                winner
        );
    }

    boolean isSettled() {
        return stalemate || winner.isPresent();
    }

    Presence presence(int seat) {
        return decisions.presence(seat);
    }

    void onSeatVacated(int seat) {
        decisions.onSeatVacated(seat);
    }

    void onSeatTakenOver(int seat) {
        decisions.onSeatTakenOver(seat);
    }

    boolean updatePresence(int seat, Presence state) {
        return decisions.updatePresence(seat, state);
    }

    boolean resumeBy(int seat) {
        return decisions.resumeBy(seat);
    }

    boolean preparing() {
        return decisions.preparing();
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
            case PREPARING -> {
                // 从已保存的首牌恢复效果。迟到的 tick 也从此刻起给足首个决策的完整时限。
                penalty = RoundOpening.resolve(top().kind(), turns);
                resumeTurn();
            }
            case NORMAL -> {
                if (zones.canDraw()) drawCards(seat, 1, DrawObserver.Cause.TIMEOUT);
                advance(false);
            }
            case KEEP -> throw new IllegalStateException("Legacy KEEP decision must be migrated on restore");
            case BONUS -> advance(false);
            case COLOR -> applyColor(random.timeoutColor(hand(seat)));
            case ORDINARY, UNDEFENDED_ORDINARY -> applyPenalty(seat);
            case LIGHTNING, UNDEFENDED_LIGHTNING -> applyLightning(seat);
        }
        return true;
    }

    boolean canDraw() {
        return current().isPresent() && pending == null && response() == PenaltyResponse.NONE
                && !turns.bonus() && zones.canDraw();
    }

    Result draw(UUID actor, Window request) {
        if (!canDraw()) return Result.REJECTED;
        if (decisions.tryAccept(actor, request, List.of(), List::isEmpty).isEmpty()) return Result.REJECTED;

        drawCards(request.seat(), 1, DrawObserver.Cause.VOLUNTARY);
        advance(false);
        return Result.KEPT;
    }

    private void drawCards(int seat, int count, DrawObserver.Cause cause) {
        int received = zones.draw(seat, count, emit).size();
        draws.received(cause, received, zones.handSize(seat));
    }

    // 旧档 KEEP 已在读档阶段迁移，运行期不再存在摸后保留窗口。
    Result keep(UUID actor, Window request) {
        return Result.REJECTED;
    }

    // 单线程内只在本次操作期间采集。连续自动摸牌共享同一顺序，异常退出也不保留上次列表。
    <T> T collect(List<PublicAction.Event> events, Supplier<T> operation) {
        if (emit != IGNORE) throw new IllegalStateException("Nested action collection");
        boolean settledBefore = isSettled();
        emit = events::add;
        try {
            T result = operation.get();
            // 只记录首次进入终局的边界，读档、过期请求和后续 tick 都不重播。
            if (!settledBefore && isSettled()) emit.accept(new PublicAction.RoundEnded(winner));
            return result;
        } finally {
            emit = IGNORE;
        }
    }

    Result play(UUID actor, Window request, List<String> ids) {
        if (stalemate || winner.isPresent() || pending != null) return Result.REJECTED;
        Optional<List<Card>> accepted = decisions.tryAccept(actor, request, ids,
                cards -> legalPlay(request.seat(), cards));
        if (accepted.isEmpty()) return Result.REJECTED;

        int seat = request.seat();
        List<Card> cards = accepted.get();
        int before = zones.handSize(seat);
        zones.beginPlay(seat, cards);
        // 只投影已通过校验的提交序列。清空附带的数字牌从未公开，不能从弃牌区反推。
        for (Card card : cards) emit.accept(PublicAction.Played.fromRevealed(seat, card));
        Card last = cards.get(cards.size() - 1);
        if (lightning.hit()) {
            // 防御闪电不替换桌面顶牌，也不影响同回合的普通惩罚。
            zones.discard(last);
            lightning.expire();
            Result result = finishHandChange(seat, before);
            if (result != Result.WON) {
                emit.accept(new CardEffect.Shielded(seat, ShieldUse.LIGHTNING));
                resumeTurn();
            }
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
        if (last.kind() == CardKind.CLEAR_COLOR) {
            zones.discardNumbers(seat, last.color());
            emit.accept(new PublicAction.Cleared(seat, before - zones.handSize(seat)));
        }

        // 必须先判断整手出完，最后一张万能牌无需选色，攻击也不再传给下家。
        Result result = finishHandChange(seat, before);
        if (result == Result.WON) {
            // 只有刚盖顶的万能牌未选色。用护盾挡闪电获胜走上方分支，保留原顶牌的指定色。
            if (last.kind() == CardKind.WILD || last.kind() == CardKind.WILD_DRAW_FOUR) {
                colors = new TableColors(CardColor.NONE, colors.lightning());
            }
            return result;
        }
        return resolvePlay(seat, last, result);
    }

    private boolean legalPlay(int seat, List<Card> cards) {
        if (response() != PenaltyResponse.NONE) {
            return cards.size() == 1 && responseCards(seat).contains(cards.get(0));
        }
        if (turns.bonus() && cards.size() != 1) return false;
        return PlaySelection.evaluate(top(), colors, zones.lightning().isPresent(),
                hand(seat), cards).canSubmit();
    }

    private Result resolvePlay(int seat, Card last, Result result) {
        switch (last.kind()) {
            case REVERSE -> {
                turns.reverse();
                emit.accept(new CardEffect.Reversed(seat, turns.nextSeat(), turns.clockwise(), penalty.active()));
                // 防御反转只改变方向并传回惩罚，双人奖励仅限主动出牌。
                if (!penalty.active() && turns.grantBonus() && hasPlay(seat)) {
                    decisions.open(seat, DecisionTimeout.BONUS);
                    emit.accept(new CardEffect.BonusGranted(seat));
                } else if (penalty.active()) {
                    sendPenalty(last.kind());
                } else advance(false);
            }
            case DRAW_TWO -> startAttack(last.kind());
            // 防御跳过消耗自己的回合，不能再越过下一位响应者。
            case SKIP -> {
                if (penalty.active()) sendPenalty(last.kind());
                else advance(true);
            }
            case SHIELD -> {
                emit.accept(new CardEffect.Shielded(seat, penalty.active() ? ShieldUse.ORDINARY : ShieldUse.ACTIVE));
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
        emit.accept(new CardEffect.ColorChosen(pending.seat(), choice));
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
        sendPenalty(kind);
    }

    private void sendPenalty(CardKind via) {
        emit.accept(new CardEffect.PenaltySent(turns.current().seat(), turns.nextSeat(), via, penalty.amount()));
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

    private DecisionTimeout responseTimeout() {
        return DecisionTimeout.forResponse(response(), !responseCards(turns.current().seat()).isEmpty());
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
        emit.accept(new CardEffect.PenaltyAccepted(seat, penalty.amount()));
        drawCards(seat, penalty.amount(), DrawObserver.Cause.ORDINARY);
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
        // 罚摸完成后才让闪电进入可回收区，随后本席仍可能触发正常自动摸牌。
        emit.accept(new LightningEffect.Accepted(seat, lightning.power()));
        drawCards(seat, lightning.power(), DrawObserver.Cause.LIGHTNING);
        lightning.expire();
        resumeTurn();
    }

    private void advance(boolean skipNext) {
        turns.advance(skipNext);
        checkLightning();
        resumeTurn();
    }

    private void checkLightning() {
        if (lightning.power() == 0) return;
        int seat = turns.current().seat();
        // 已按最新方向进入本席，此时才能确定来源。奖励出牌和选色期间不传递。
        emit.accept(new LightningEffect.Passed(turns.previousSeat(), seat, turns.clockwise(), lightning.power()));
        CardColor target = colors.lightning();
        CardColor rolled = lightning.check(target);
        emit.accept(new LightningEffect.Checked(seat, target, rolled, lightning.power()));
    }

    private boolean hasPlay(int seat) {
        // 所有组合的首张都必须能单出，因此无需枚举组合。
        return hand(seat).stream().anyMatch(card ->
                SinglePlay.matches(top(), colors, card, zones.lightning().isPresent()));
    }

    // 当前席位已判定过闪电，仅为自动推进到的新席位判定。
    private void resumeTurn() {
        // 被跳过的席位仍要先处理闪电。跨请求或读档后，从当前方向还原出牌席。
        if (turns.current().skipped() && response() == PenaltyResponse.NONE) {
            emit.accept(new CardEffect.Skipped(turns.previousSeat(), turns.current().seat()));
        }
        // 自动摸牌算一次有效行动，重新计算僵局；连续多席用循环推进，避免递归。
        while (turns.seekDecision(() -> response() != PenaltyResponse.NONE,
                seat -> zones.canDraw() || hasPlay(seat), this::checkLightning)) {
            int seat = turns.current().seat();
            PenaltyResponse source = response();
            if (source != PenaltyResponse.NONE || hasPlay(seat)) {
                decisions.open(seat, responseTimeout());
                return;
            }
            drawCards(seat, 1, DrawObserver.Cause.FORCED);
            turns.advance(false);
            checkLightning();
        }
        stalemate = true;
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
        int remaining = zones.handSize(seat);
        if (remaining == 0) {
            winner = OptionalInt.of(seat);
            penalty = DrawPenalty.NONE;
            pending = null;
            return Result.WON;
        }
        if (before >= 2 && remaining == 1) {
            emit.accept(new PublicAction.AnnouncedOne(seat));
            return Result.ANNOUNCE_ONE;
        }
        return Result.PLAYED;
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

    int discardPileSize() {
        return zones.discardPileSize();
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
