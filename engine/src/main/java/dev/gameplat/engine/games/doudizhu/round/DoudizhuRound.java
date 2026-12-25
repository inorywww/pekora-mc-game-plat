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

    private void deal(PokerDeal deal, int first) {
        cards = new RoundCards(seats, deal);
        bidding = new Bidding(seats, first);
        enter(Phase.DEAL, 1_500);
    }

    public Phase phase() { return phase; }
    public long window() { return window; }
    public long remainingMillis() { return remaining; }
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
    public List<PokerCard> bottom() { return cards.bottom(); }
    public List<PokerCard> played() { return cards.played(); }
    public int bombs() { return turns == null ? 0 : turns.bombs(); }
    public boolean rocketPlayed() { return turns != null && turns.rocketPlayed(); }
    public Map<Integer, Integer> playCounts() { return turns == null ? Map.of() : turns.playCounts(); }
    public Optional<Move> lastMove() { return turns == null ? Optional.empty() : turns.lastMove(); }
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
            case FOLLOW -> pass(false);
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
            settlement = Settlement.calculate(landlord.orElseThrow(), seat, bidMultiplier(), doubles,
                    bombs(), rocketPlayed(), playCounts());
            enter(Phase.FINISH, 1_500);
        } else {
            long delay = switch (pattern.get().kind()) {
                case BOMB -> 1_500;
                case ROCKET -> 2_500;
                default -> 600;
            };
            afterMove(delay);
        }
        return true;
    }

    private void bid(Action action) {
        bidding.accept(action);
        if (bidding.finished() && candidate().isEmpty() && dealNumber == 1) {
            enter(Phase.REDEAL, 2_000);
        } else {
            enter(Phase.SHOW_BID, action == Action.CALL ? 800 : action == Action.ROB ? 1_000 : 600);
        }
    }

    private void afterBid() {
        if (bidding.finished()) {
            landlord = OptionalInt.of(candidate().orElse(forcedSeat));
            enter(Phase.LANDLORD, 1_000);
        } else if (firstCaller().isPresent()) {
            enter(Phase.ROB, 8_000);
        } else {
            enter(Phase.CALL, 10_000);
        }
    }

    private void revealDoubles() {
        var results = new HashMap<>(choices);
        for (int seat : seats.counterclockwise()) results.putIfAbsent(seat, false);
        doubles = Map.copyOf(results);
        if (forced()) enter(Phase.LEAD, 30_000);
        else enter(Phase.SHOW_DOUBLES, 1_500);
    }

    private void afterMove(long delay) {
        // 无解时把出牌或过牌的展示并入自动等待，不额外追加一次领出过渡。
        if (turns.mustPass(cards)) enter(Phase.AUTO_PASS, 2_000);
        else enter(Phase.PLAY_PAUSE, delay);
    }

    private void pass(boolean automatic) {
        turns.pass();
        if (!automatic) {
            afterMove(800);
        } else if (turns.mustPass(cards)) {
            enter(Phase.AUTO_PASS, 1_000);
        } else {
            openTurn();
        }
    }

    private void openTurn() {
        if (target().isEmpty()) enter(Phase.LEAD, 20_000);
        else enter(Phase.FOLLOW, 15_000);
    }

    private void enter(Phase next, long millis) {
        phase = next;
        remaining = millis;
        window++;
    }

    /** 只推进未暂停的毫秒数。长 tick 可追赶连续展示，但决策开启或超时后必须停在新窗口。 */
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
            case FOLLOW -> pass(false);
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
            case DEAL -> enter(Phase.CALL, 10_000);
            case SHOW_BID -> afterBid();
            case REDEAL -> {
                dealNumber++;
                deal(PokerDeal.seeded(redealSeed, seats.counterclockwise()), seats.next(openingSeat));
            }
            case LANDLORD -> {
                cards.reveal(landlord.orElseThrow());
                turns = new PlayState(seats, landlord.orElseThrow());
                enter(Phase.REVEAL, 2_000);
            }
            case REVEAL -> {
                if (forced()) revealDoubles();
                else enter(Phase.DOUBLE, 8_000);
            }
            case SHOW_DOUBLES -> enter(Phase.LEAD, 30_000);
            case PLAY_PAUSE -> openTurn();
            case AUTO_PASS -> pass(true);
            case FINISH -> enter(Phase.SETTLED, 0);
            default -> throw new IllegalStateException("Unexpected display in " + phase);
        }
    }
}
