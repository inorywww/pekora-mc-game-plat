package dev.gameplat.common.game.colorcards.view;

import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 所有观察者共用。手牌行按绕桌顺序排列，椅号用于定位正位和角位，朝向由世界方块提供。 */
public record ColorCardsTabletop(UUID tableId, UUID roundId, Phase phase, PublicPiles piles,
                                 List<Hand> hands, Optional<PublicTurn> turn) {
    public static final int MAX_ACTIONS = 32;
    // 连续自动摸牌可能跨越整副牌，每次还可能传递、判定闪电。
    public static final int MAX_EVENTS = 512;

    public enum Phase { PLAYING, PAUSED, SETTLED }

    // 逻辑席位用于定位动作，椅位用于摆放牌背。让座后两者及报单状态都保留。
    public record Hand(int seat, int chairIndex, Optional<UUID> operator, int count) {
        public Hand {
            if (seat < 0) throw new IllegalArgumentException("Invalid logical seat");
        }

        public boolean oneCardLeft() {
            return count == 1;
        }
    }

    public ColorCardsTabletop {
        hands = List.copyOf(hands);
        if (hands.stream().map(Hand::seat).distinct().count() != hands.size()) {
            throw new IllegalArgumentException("Duplicate logical seat");
        }
        if (turn.isPresent() != (phase != Phase.SETTLED)
                || (turn.isPresent() && hands.stream().noneMatch(hand -> hand.seat() == turn.get().seat()))) {
            throw new IllegalArgumentException("Invalid tabletop turn");
        }
    }

    /** 只忽略同一阶段的自然走时。暂停、恢复和进入新阶段时发送的仍是含精确进度的原快照。 */
    public boolean sameSyncState(ColorCardsTabletop other) {
        if (turn.isEmpty() || turn.get().wheel().isEmpty()) return equals(other);
        if (other == null || other.turn.isEmpty() || phase != other.phase || !tableId.equals(other.tableId)
                || !roundId.equals(other.roundId) || !piles.equals(other.piles) || !hands.equals(other.hands)) return false;
        var a = turn.get();
        var b = other.turn.get();
        return a.seat() == b.seat() && a.preparing() == b.preparing() && a.clockwise() == b.clockwise()
                && a.penalty() == b.penalty() && a.bolt().equals(b.bolt())
                && a.transitionMillis() == b.transitionMillis() && sameWheel(a.wheel(), b.wheel());
    }

    static boolean sameWheel(Optional<PublicWheel> a, Optional<PublicWheel> b) {
        if (a.isEmpty() || b.isEmpty()) return a.isEmpty() && b.isEmpty();
        return a.get().stage() == b.get().stage() && a.get().withElapsed(b.get().elapsedMillis()).equals(b.get());
    }
}
