package dev.gameplat.common.game.texasholdem.network;

import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public record HoldemState(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId,
                          HoldemView view, Map<Integer, String> names, int self, int actor, int seconds,
                          boolean paused, boolean canResume, boolean canClear, long revision, long token,
                          Optional<BetDecision> decision, boolean confirming, HoldemMotion motion,
                          HoldemDrivers drivers, boolean needsMaidReplacement, boolean confirmingReplacement, HoldemReady ready) {
    public HoldemState(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId,
                          HoldemView view, Map<Integer, String> names, int self, int actor, int seconds,
                          boolean paused, boolean canResume, boolean canClear, long revision, long token,
                          Optional<BetDecision> decision, boolean confirming, HoldemMotion motion,
                          HoldemDrivers drivers, boolean needsMaidReplacement, boolean confirmingReplacement) {
        this(dimension, center, tableId, roundId, view, names, self, actor, seconds, paused, canResume, canClear,
                revision, token, decision, confirming, motion, drivers, needsMaidReplacement, confirmingReplacement,
                HoldemReady.NONE);
    }

    public HoldemState(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId,
                       HoldemView view, Map<Integer, String> names, int self, int actor, int seconds,
                       boolean paused, boolean canResume, boolean canClear, long revision, long token,
                       Optional<BetDecision> decision, boolean confirming, HoldemMotion motion) {
        this(dimension, center, tableId, roundId, view, names, self, actor, seconds, paused, canResume, canClear,
                revision, token, decision, confirming, motion, HoldemDrivers.EMPTY, false, false);
    }

    public boolean managementDialog() {
        return confirming || confirmingReplacement;
    }

    public HoldemState {
        center = center.immutable();
        names = Map.copyOf(names);
        motion = motion.forView(view);
        var occupied = new HashSet<Integer>();
        var seats = new HashSet<Integer>();
        for (var row : view.seats()) {
            if (!TexasHoldem.CHAIRS.contains(row.chairIndex()) || !occupied.add(row.chairIndex())
                    || row.seatId() < 0 || !seats.add(row.seatId())) {
                throw new IllegalArgumentException("Invalid seat assignment");
            }
        }
        if (seats.size() < 2 || !names.keySet().equals(seats) || self != -1 && !seats.contains(self)
                || actor != -1 && !seats.contains(actor) || decision.isPresent() && (paused || actor != self
                || decision.get().seat() != self)) {
            throw new IllegalArgumentException("Invalid seat or decision");
        }
        drivers.validate(seats, self);
        if (ready.total() > 0 && (self < 0 || ready.total() > seats.size() || decision.isPresent()
                || view.score().isPresent() || view.result().filter(r -> r.readingMillis() > 0).isEmpty())) {
            throw new IllegalArgumentException("Invalid settlement phase");
        }
        if (needsMaidReplacement && (self < 0 || !paused || !canResume)
                || confirmingReplacement && (!needsMaidReplacement || confirming)) {
            throw new IllegalArgumentException("Invalid replacement confirmation");
        }
        if (motion.seats() != 0 && motion.seats() != seats.size()
                || motion.actions().stream().anyMatch(a -> a.seat() >= 0 && !seats.contains(a.seat()))
                || motion.fromBoard() > view.board().size() || !seats.containsAll(motion.collecting().keySet())
                || motion.pusher() != -1 && !seats.contains(motion.pusher())
                || motion.refundSeat() != -1 && !seats.contains(motion.refundSeat())) {
            throw new IllegalArgumentException("Invalid chip movement");
        }
        if (self == -1 && (!view.ownCards().isEmpty() || !view.showdown().isEmpty() || view.result().isPresent()
                || view.score().isPresent() || decision.isPresent())) {
            throw new IllegalArgumentException("Private payload for non-participant");
        }
        for (var row : view.seats()) {
            if (row.folded() && view.showdown().containsKey(row.seatId())) {
                throw new IllegalArgumentException("Folded cards at showdown");
            }
        }
        if (!seats.containsAll(view.showdown().keySet())) throw new IllegalArgumentException("Unknown showdown seat");
    }
}
