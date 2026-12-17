package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.LongSupplier;

/** 四色牌每次只等待一个席位。在对局线程上串行校验并消费决策。 */
final class RoundDecisions {
    record Window(UUID roundId, long number, int seat) {}

    private final UUID roundId;
    private final RoundSeats seats;
    private final CardZones zones;
    private final DecisionClock clock;
    private DecisionTimeout timeout;
    private long sequence;
    private Window current;

    RoundDecisions(UUID roundId, RoundSeats seats, CardZones zones) {
        this(roundId, seats, zones, DecisionTimeout.MONOTONIC_MILLIS);
    }

    RoundDecisions(UUID roundId, RoundSeats seats, CardZones zones, LongSupplier clockMillis) {
        clock = new DecisionClock(clockMillis, seats.clockwise());
        this.roundId = Objects.requireNonNull(roundId);
        this.seats = seats;
        this.zones = zones;
        if (!zones.hasSeats(seats.clockwise())) {
            throw new IllegalArgumentException("Hands do not match round seats");
        }
    }

    Window open(int seat) {
        return open(seat, DecisionTimeout.NORMAL);
    }

    Window open(int seat, DecisionTimeout timeout) {
        if (!seats.clockwise().contains(seat)) throw new IllegalArgumentException("Unknown seat: " + seat);
        if (current != null) throw new IllegalStateException("Decision already open");
        this.timeout = timeout;
        clock.start(seat, timeout.millis);
        current = new Window(roundId, ++sequence, seat);
        return current;
    }

    long remainingMillis() {
        return current == null ? 0 : clock.remaining();
    }

    boolean paused() {
        return clock.paused();
    }

    boolean seated(int seat) {
        return clock.seated(seat);
    }

    boolean updatePresence(int seat, Presence state) {
        if (current == null || !clock.update(seat, state)) return false;
        // 归位后作废离开前的请求，但不能重新发放整段时间。
        if (current.seat() == seat) current = new Window(roundId, ++sequence, seat);
        return true;
    }

    boolean resumeBy(int seat) {
        return current != null && clock.resumeBy(seat);
    }

    // 先消费过期窗口，再执行动作。新窗口独立计时，不补执行错过的回合。
    Optional<DecisionTimeout> takeExpired() {
        if (current == null || paused() || remainingMillis() > 0) return Optional.empty();
        current = null;
        return Optional.of(timeout);
    }

    Optional<Window> current() {
        return Optional.ofNullable(current);
    }

    /**
     * actor 来自服务端身份。合法性检查只读，成功后才允许执行摸牌、洗牌等副作用。
     * 无需选牌的动作可传空列表，由具体动作检查数量和阶段。
     */
    Optional<List<Card>> tryAccept(UUID actor, Window request, List<String> ids,
                                   Predicate<List<Card>> legal) {
        if (current == null || paused() || remainingMillis() == 0 || !current.equals(request)
                || !seated(current.seat()) || !seats.controls(actor, current.seat())) {
            return Optional.empty();
        }
        List<Card> hand = zones.hand(current.seat());
        if (ids.size() > hand.size()) return Optional.empty();

        // 从本人手牌逐张取出副本，保留点击顺序，同时拒绝重复、未知及他人的牌。
        Map<String, Card> remaining = new HashMap<>();
        for (Card card : hand) remaining.put(card.id(), card);
        List<Card> ordered = new ArrayList<>(ids.size());
        for (String id : ids) {
            Card card = remaining.remove(id);
            if (card == null) return Optional.empty();
            ordered.add(card);
        }
        List<Card> selection = List.copyOf(ordered);
        if (!legal.test(selection)) return Optional.empty();

        current = null;
        return Optional.of(selection);
    }
}
