package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStarted;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStopped;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

final class DrawTracker extends DrawCounts implements DrawObserver {
    static final boolean LEGACY = false;
    static final int HAND_SIZE = RoundOpening.HAND_SIZE;
    private final ArrayList<PublicAction.Event> events = new ArrayList<>();

    // 历史 5.0.1 和转盘上线前的护盾版是两个不同的对照组。
    private static final StandardDeck DECK = Boolean.getBoolean("compare.shield")
            ? StandardDeck.CURRENT : StandardDeck.WHEEL;

    static RoundRandom deal(long seed, RoundSeats seats) {
        return RoundRandom.seeded(seed, seats.clockwise(), DECK);
    }

    ColorCardsRound start(UUID id, RoundSeats seats, RoundRandom random, LongSupplier clock) {
        return new ColorCardsRound(id, seats, random, clock, this);
    }

    @Override
    public void received(Cause cause, int count, int handSize) {
        if (handSize > peak) peak = handSize;
        gained += count;
        switch (cause) {
            case VOLUNTARY -> voluntary += count;
            case FORCED -> forced += count;
            case TIMEOUT -> timeoutDraws += count;
            case ORDINARY -> ordinary += count;
            case LIGHTNING -> lightning += count;
            case WHEEL -> wheel += count;
        }
    }

    @Override
    boolean automatic(ColorCardsRound round) {
        return round.preparing() || round.transitioning() || round.automatic();
    }

    @Override
    <T> T observe(ColorCardsRound round, Supplier<T> operation) {
        int before = gained, beforeWheel = wheel, beforeSoda = lightning;
        // 顶牌和场上的汽水均不可回收。先记下本批最多能发几张。
        int available = round.stockSize() + round.discardPileSize() - 1;
        events.clear();
        T result = round.collect(events, operation);
        var phase = round.publicWheel().orElse(null);
        int drawn = 0;
        boolean started = false, stopped = false, checked = false, hit = false;
        for (var event : events) {
            if (event instanceof WheelStarted start) {
                if (started || phase == null || phase.source() != start.source() || phase.target() != start.target()) {
                    throw new IllegalStateException("Unexpected wheel start");
                }
                started = true;
            } else if (event instanceof WheelStopped stop) {
                if (stopped || phase == null || phase.target() != stop.target() || phase.sector() != stop.sector()) {
                    throw new IllegalStateException("Unexpected wheel result");
                }
                stopped = true;
            } else if (event instanceof LightningEffect.Checked check && phase != null) {
                if (checked || check.seat() != phase.target() || check.rolledColor() != phase.rolled()) {
                    throw new IllegalStateException("Unexpected soda check after wheel");
                }
                checked = true;
                hit = check.hit();
            } else if (event instanceof PublicAction.Drew draw) {
                if (phase != null && (phase.target() != draw.seat() || !(stopped || hit))) {
                    throw new IllegalStateException("Premature or misdirected draw");
                }
                drawn += draw.count();
            }
        }
        if (drawn != gained - before || started != (phase != null && phase.stage() == Stage.SPIN)
                || stopped != (phase != null && phase.stage() == Stage.DEAL)
                || checked != (phase != null && phase.stage() == Stage.SODA)) {
            throw new IllegalStateException("Events disagree with hand gains or wheel phase");
        }
        int amount = stopped ? Wheel.amount(phase.sector()) : 0;
        if (wheel - beforeWheel != Math.min(available, amount)
                || (phase != null && lightning - beforeSoda != (hit ? Math.min(available, phase.power()) : 0))) {
            throw new IllegalStateException("Incorrect wheel or soda draw count");
        }
        if (stopped) switch (amount) {
            case 0 -> wheel0++;
            case 2 -> wheel2++;
            case 4 -> wheel4++;
            case 8 -> wheel8++;
            default -> throw new IllegalStateException("Unknown wheel amount");
        }
        if (hit) {
            wheelSodaHits++;
            wheelSodaDraws += lightning - beforeSoda;
        }
        return result;
    }

    void after(Set<Action> actions, Action action, int before, int after) {
        // 新版一次操作可能跨席摸牌，统一由 received 统计。
    }
}
