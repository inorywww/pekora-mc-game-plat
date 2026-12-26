package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;
import dev.gameplat.engine.games.doudizhu.rules.PlayPattern;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** 单局权威规则状态。调用方串行推进有效游戏时间，并负责把操作者映射到本局逻辑席。 */
public final class DoudizhuRound {
    public record Bid(int seat, Action action) {}

    /** 空牌表示过牌，主动、超时和无解使用相同的公开动作。 */
    public record Move(int seat, List<PokerCard> cards) {
        public Move {
            cards = List.copyOf(cards);
        }
    }

    private final DoudizhuSeats seats;
    private final int openingSeat;
    private final long redealSeed;
    private final int forcedSeat;
    private final Map<Integer, Boolean> choices = new HashMap<>();

    private RoundCards cards;
    private Bidding bidding;
    private int dealNumber = 1;
    private OptionalInt landlord = OptionalInt.empty();
    private Map<Integer, Boolean> doubles = Map.of();
    private PlayState turns;
    private Settlement settlement;
    private Phase phase;
    private long remaining;
    private long window;

    public static DoudizhuRound seeded(DoudizhuSeats seats, long seed) {
        var random = new Random(seed);
        var order = seats.counterclockwise();
        var deal = PokerDeal.seeded(random.nextLong(), order);
        return new DoudizhuRound(seats, deal, order.get(random.nextInt(order.size())), random.nextLong());
    }

    /** 指定第一轮牌序与首个叫牌机会，后续重发和强制地主仍可由种子复现。 */
    public DoudizhuRound(DoudizhuSeats seats, PokerDeal deal, int openingSeat, long seed) {
        var order = seats.counterclockwise();
        if (!order.contains(openingSeat)) throw new IllegalArgumentException("Unknown opening seat");
        this.seats = seats;
        this.openingSeat = openingSeat;
        var random = new Random(seed);
        redealSeed = random.nextLong();
        forcedSeat = order.get(random.nextInt(order.size()));
        deal(deal, openingSeat);
    }

    public RoundSnapshot snapshot() {
        var hands = new HashMap<Integer, List<PokerCard>>();
        for (int seat : seats.counterclockwise()) hands.put(seat, cards.hand(seat));
        return new RoundSnapshot(openingSeat, redealSeed, forcedSeat, dealNumber, phase, remaining,
                bids(), choices, hands, turns == null ? hiddenBottom() : bottom(), played(),
                Optional.ofNullable(turns).map(PlayState::snapshot));
    }

    public static DoudizhuRound restore(DoudizhuSeats seats, RoundSnapshot saved) {
        return new DoudizhuRound(seats, saved);
    }

    private DoudizhuRound(DoudizhuSeats seats, RoundSnapshot saved) {
        this.seats = seats;
        openingSeat = saved.openingSeat();
        redealSeed = saved.redealSeed();
        forcedSeat = saved.forcedSeat();
        dealNumber = saved.dealNumber();
        phase = saved.phase();
        bidding = RoundValidation.bidding(seats, saved);
        if (phase == Phase.LANDLORD || saved.turn().isPresent()) {
            landlord = OptionalInt.of(candidate().orElse(forcedSeat));
        }
        choices.putAll(saved.choices());
        RoundValidation.check(seats, saved, landlord, forced());
        // 旧自动窗口只保存剩余时间，没有原始总时长。保留短余量，超过新时限的按新上限续计。
        remaining = phase == Phase.AUTO_PASS ? Math.min(saved.remainingMillis(), RoundTiming.AUTO_PASS_MS)
                : saved.remainingMillis();
        cards = new RoundCards(saved);
        if (saved.turn().isPresent()) {
            turns = new PlayState(seats, saved.turn().get());
            if (phase != Phase.REVEAL && phase != Phase.DOUBLE) doubles = revealedChoices();
            if (phase == Phase.FINISH || phase == Phase.SETTLED) {
                settlement = calculateResult(turns.leader());
            }
        }
        renewWindow();
    }

    /** 接替和重载只撤销在途请求，不改变本局剩余时限及已锁定的个人选择。 */
    public void renewWindow() {
        window = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE - 1_000);
    }

    private void deal(PokerDeal deal, int first) {
        cards = new RoundCards(seats, deal);
        bidding = new Bidding(seats, first);
        enter(Phase.DEAL, RoundTiming.DEAL_MS);
    }

    public Phase phase() { return phase; }
    public long window() { return window; }
    public long remainingMillis() { return remaining; }
    /** 无解时也显示正常跟牌阶段，沿用同一起点和进度，避免提前透露本席能否压牌。 */
    public Phase publicPhase() { return phase == Phase.AUTO_PASS ? Phase.FOLLOW : phase; }
    public long publicRemainingMillis() {
        return phase == Phase.AUTO_PASS
                ? Phase.FOLLOW.decisionSeconds(false) * 1_000L - (RoundTiming.AUTO_PASS_MS - remaining)
                : remaining;
    }
    public int dealNumber() { return dealNumber; }
    public List<Bid> bids() { return bidding.bids(); }
    public OptionalInt firstCaller() { return bidding.firstCaller(); }
    public OptionalInt candidate() { return bidding.candidate(); }
    public OptionalInt landlord() { return landlord; }
    public boolean forced() { return landlord.isPresent() && firstCaller().isEmpty(); }
    public int bidMultiplier() { return bidding.multiplier(); }
    public Set<Integer> chosenSeats() { return Set.copyOf(choices.keySet()); }
    public Map<Integer, Boolean> doubles() { return doubles; }

    /** 服务端私有数据，不能把整局对象当作面向接收者的视图。 */
    public List<PokerCard> hand(int seat) { return cards.hand(seat); }
    List<PokerCard> hiddenBottom() { return cards.hiddenBottom(); }
    public int handSize(int seat) { return cards.hand(seat).size(); }
    public List<PokerCard> bottom() { return cards.bottom(); }
    public List<PokerCard> played() { return cards.played(); }
    public int bombs() { return turns == null ? 0 : turns.bombs(); }
    public boolean rocketPlayed() { return turns != null && turns.rocketPlayed(); }
    public Map<Integer, Integer> playCounts() { return turns == null ? Map.of() : turns.playCounts(); }
    public Optional<Move> lastMove() { return turns == null ? Optional.empty() : turns.lastMove(); }
    public Map<Integer, Move> moves() { return turns == null ? Map.of() : turns.moves(); }
    public Optional<PlayPattern> target() { return turns == null ? Optional.empty() : turns.target(); }
    public List<PokerCard> targetCards() { return turns == null ? List.of() : turns.targetCards(); }
    public OptionalInt leader() { return turns == null ? OptionalInt.empty() : OptionalInt.of(turns.leader()); }
    public Optional<Settlement> settlement() { return Optional.ofNullable(settlement); }

    public Set<Action> actions(int seat) {
        if (!seats.counterclockwise().contains(seat)) return Set.of();
        return switch (phase) {
            case CALL -> seat == bidding.actor() ? Set.of(Action.CALL, Action.DECLINE_CALL) : Set.of();
            case ROB -> seat == bidding.actor() ? Set.of(Action.ROB, Action.DECLINE_ROB) : Set.of();
            case DOUBLE -> choices.containsKey(seat) ? Set.of() : Set.of(Action.DOUBLE, Action.DECLINE_DOUBLE);
            case LEAD -> seat == turns.actor() ? Set.of(Action.PLAY) : Set.of();
            case FOLLOW -> seat == turns.actor() ? Set.of(Action.PLAY, Action.PASS) : Set.of();
            case AUTO_PASS -> seat == turns.actor() ? Set.of(Action.PASS) : Set.of();
            default -> Set.of();
        };
    }

    public boolean act(int seat, long token, Action action) {
        if (token != window || action == null || action == Action.PLAY || !actions(seat).contains(action)) return false;
        switch (phase) {
            case CALL, ROB -> bid(action);
            case DOUBLE -> {
                // 三席共用一个决策窗口。单人锁定不改变其他席位的序号或剩余时间。
                choices.put(seat, action == Action.DOUBLE);
                if (choices.size() == seats.counterclockwise().size()) revealDoubles();
            }
            case FOLLOW, AUTO_PASS -> pass();
            default -> throw new IllegalStateException("Unexpected action in " + phase);
        }
        return true;
    }

    public boolean play(int seat, long token, List<PokerCard> selected) {
        if (token != window || selected == null || !actions(seat).contains(Action.PLAY)) return false;
        var pattern = phase == Phase.LEAD ? PlayRules.lead(hand(seat), selected)
                : PlayRules.follow(hand(seat), selected, target().orElseThrow());
        if (pattern.isEmpty()) return false;
        cards.play(seat, selected);
        boolean finished = hand(seat).isEmpty();
        turns.played(selected, pattern.get(), finished);
        if (finished) {
            // 末手炸弹和出牌次数已入账。立即冻结唯一结果，结算展示取代所有后续响应。
            settlement = calculateResult(seat);
            enter(Phase.FINISH, RoundTiming.FINISH_MS);
        } else {
            enter(Phase.PLAY_PAUSE, RoundTiming.playMillis(pattern.get().kind()));
        }
        return true;
    }

    private Settlement calculateResult(int finisher) {
        return Settlement.calculate(landlord.orElseThrow(), finisher, bidMultiplier(), doubles,
                bombs(), rocketPlayed(), playCounts());
    }

    private void bid(Action action) {
        bidding.accept(action);
        if (bidding.finished() && candidate().isEmpty() && dealNumber == 1) {
            enter(Phase.REDEAL, RoundTiming.REDEAL_MS);
        } else {
            enter(Phase.SHOW_BID, RoundTiming.bidMillis(action));
        }
    }

    private void afterBid() {
        if (bidding.finished()) {
            landlord = OptionalInt.of(candidate().orElse(forcedSeat));
            enter(Phase.LANDLORD, RoundTiming.LANDLORD_MS);
        } else if (firstCaller().isPresent()) {
            decide(Phase.ROB);
        } else {
            decide(Phase.CALL);
        }
    }

    private Map<Integer, Boolean> revealedChoices() {
        var results = new HashMap<>(choices);
        for (int seat : seats.counterclockwise()) results.putIfAbsent(seat, false);
        return Map.copyOf(results);
    }

    private void revealDoubles() {
        doubles = revealedChoices();
        if (forced()) decide(Phase.LEAD);
        else enter(Phase.SHOW_DOUBLES, RoundTiming.SHOW_DOUBLES_MS);
    }

    private void pass() {
        turns.pass();
        // 过牌后的「不要」提示与下一席操作重叠。连续无解仍逐席开新窗口。
        openTurn();
    }

    private void openTurn() {
        if (target().isEmpty()) decide(Phase.LEAD);
        else decide(turns.mustPass(cards) ? Phase.AUTO_PASS : Phase.FOLLOW);
    }

    private void decide(Phase next) {
        enter(next, decisionMillis(next));
    }

    private long decisionMillis(Phase decision) {
        return decision.decisionSeconds(decision == Phase.LEAD && !cards.hasPlayed()) * 1_000L;
    }

    public long elapsedDecisionMillis() {
        return phase.isDecision() ? decisionMillis(phase) - remaining : 0;
    }

    private void enter(Phase next, long millis) {
        if (next == Phase.LEAD) turns.clearMoves();
        phase = next;
        remaining = millis;
        window++;
    }

    /** 长 tick 可追赶连续展示，但新开的决策和每一席自动等待都要给足时间。 */
    public void advance(long elapsedMillis) {
        if (elapsedMillis < 0) throw new IllegalArgumentException("Negative elapsed time");
        while (phase != Phase.SETTLED && elapsedMillis >= remaining) {
            elapsedMillis -= remaining;
            if (phase.isDecision()) {
                timeout();
                return;
            }
            finishDisplay();
            if (phase.isDecision()) return;
        }
        if (phase != Phase.SETTLED) remaining -= elapsedMillis;
    }

    private void timeout() {
        switch (phase) {
            case CALL -> bid(Action.DECLINE_CALL);
            case ROB -> bid(Action.DECLINE_ROB);
            case DOUBLE -> revealDoubles();
            case FOLLOW, AUTO_PASS -> pass();
            case LEAD -> {
                int actor = turns.actor();
                if (!play(actor, window, PlayState.timeoutLead(hand(actor)))) {
                    throw new IllegalStateException("Invalid timeout lead");
                }
            }
            default -> throw new IllegalStateException("Unexpected timeout in " + phase);
        }
    }

    private void finishDisplay() {
        switch (phase) {
            case DEAL -> decide(Phase.CALL);
            case SHOW_BID -> afterBid();
            case REDEAL -> {
                dealNumber++;
                deal(PokerDeal.seeded(redealSeed, seats.counterclockwise()), seats.next(openingSeat));
            }
            case LANDLORD -> {
                cards.reveal(landlord.orElseThrow());
                turns = new PlayState(seats, landlord.orElseThrow());
                enter(Phase.REVEAL, RoundTiming.REVEAL_MS);
            }
            case REVEAL -> {
                if (forced()) revealDoubles();
                else decide(Phase.DOUBLE);
            }
            case SHOW_DOUBLES -> decide(Phase.LEAD);
            case PLAY_PAUSE -> openTurn();
            case FINISH -> enter(Phase.SETTLED, 0);
            default -> throw new IllegalStateException("Unexpected display in " + phase);
        }
    }
}
