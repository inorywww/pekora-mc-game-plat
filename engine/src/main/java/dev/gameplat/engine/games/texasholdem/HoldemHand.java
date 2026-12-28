package dev.gameplat.engine.games.texasholdem;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** 单手权威状态。先校验整副牌和结转余额，盲注只能在创建本手时扣除。 */
final class HoldemHand {
    static final int SMALL_BLIND = 10;
    static final int BIG_BLIND = 20;

    record Chips(int balance, int invested) {}

    private final int number;
    private final int dealer;
    private final int smallBlind;
    private final int bigBlind;
    private final Map<Integer, Chips> chips = new HashMap<>();
    private final HoldemDeal deal;

    HoldemHand(HoldemSeats seats, int number, Map<Integer, Integer> balances,
               Supplier<List<HoldemCard>> decks, LongSupplier clockMillis) {
        this.number = number;
        dealer = seats.dealer(number);
        smallBlind = seats.clockwise().size() == 2 ? dealer : seats.next(dealer);
        bigBlind = seats.next(smallBlind);
        var opening = new HashMap<>(balances);
        checkBalances(seats.clockwise(), opening);
        var deck = HoldemCard.checkedDeck(decks.get());
        for (int seat : seats.clockwise()) {
            int amount = seat == smallBlind ? SMALL_BLIND : seat == bigBlind ? BIG_BLIND : 0;
            int stack = opening.get(seat);
            int posted = Math.min(stack, amount);
            chips.put(seat, new Chips(stack - posted, posted));
        }
        deal = new HoldemDeal(seats, dealer, deck, clockMillis);
    }

    private static void checkBalances(List<Integer> seats, Map<Integer, Integer> balances) {
        int expected = HoldemMatch.INITIAL_STACK * seats.size();
        if (balances.size() != seats.size() || !balances.keySet().containsAll(seats)
                || balances.values().stream().anyMatch(value -> value == null || value <= 0)
                || balances.values().stream().mapToLong(Integer::longValue).sum() != expected) {
            throw new IllegalArgumentException("Invalid opening balances");
        }
    }

    int number() {
        return number;
    }

    int dealer() {
        return dealer;
    }

    int smallBlind() {
        return smallBlind;
    }

    int bigBlind() {
        return bigBlind;
    }

    Chips chips(int seat) {
        var stack = chips.get(seat);
        if (stack == null) throw new IllegalArgumentException("Unknown seat: " + seat);
        return stack;
    }

    void invest(int seat, int cost) {
        var current = chips(seat);
        if (cost < 0 || cost > current.balance()) throw new IllegalArgumentException("Invalid investment");
        chips.put(seat, new Chips(current.balance() - cost, current.invested() + cost));
    }

    void refund(int seat, int amount) {
        var current = chips(seat);
        if (amount <= 0 || amount > current.invested()) throw new IllegalArgumentException("Invalid refund");
        chips.put(seat, new Chips(current.balance() + amount, current.invested() - amount));
    }

    void distribute(HandResult result) {
        if (pot() == 0 || !result.changes().keySet().equals(chips.keySet())) {
            throw new IllegalStateException("Invalid or repeated distribution");
        }
        chips.replaceAll((seat, stack) -> new Chips(result.changes().get(seat).balance(), 0));
        deal.close();
    }

    Map<Integer, Integer> balances() {
        var balances = new HashMap<Integer, Integer>();
        chips.forEach((seat, stack) -> balances.put(seat, stack.balance()));
        return Map.copyOf(balances);
    }

    int pot() {
        return chips.values().stream().mapToInt(Chips::invested).sum();
    }

    HoldemDeal deal() {
        return deal;
    }
}
