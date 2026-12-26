package dev.gameplat.engine.games.colorcards.event;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.rules.Wheel;

import java.util.Objects;

import static dev.gameplat.engine.games.colorcards.event.PublicAction.validateSeat;

/** 已生效的公开牌效。跨席动作使用逻辑席位，同席动作只记录本席。 */
public sealed interface CardEffect extends PublicAction.Event {
    record ColorChosen(int seat, CardColor color) implements CardEffect {
        public ColorChosen {
            validateSeat(seat);
            if (color == null || color == CardColor.NONE) throw new IllegalArgumentException("Missing color");
        }
    }

    /** target 是新方向的相邻席，额外出牌仍由本席执行。 */
    record Reversed(int source, int target, boolean clockwise, boolean defense) implements CardEffect {
        public Reversed {
            validateRoute(source, target);
        }
    }

    record BonusGranted(int seat) implements CardEffect {
        public BonusGranted {
            validateSeat(seat);
        }
    }

    /** 主动与到期共用同一结果。bonus 为真表示放弃反转奖励，否则表示无牌可摸的空过。 */
    record TurnPassed(int seat, boolean bonus) implements CardEffect {
        public TurnPassed {
            validateSeat(seat);
        }
    }

    record Skipped(int source, int target) implements CardEffect {
        public Skipped {
            validateRoute(source, target);
        }
    }

    /** amount 是传递后的累计值。反转和跳过只传递，不增加张数。 */
    record PenaltySent(int source, int target, CardKind via, int amount) implements CardEffect {
        public PenaltySent {
            validateRoute(source, target);
            validatePenalty(amount);
            switch (via) {
                case DRAW_TWO, REVERSE, SKIP -> {}
                case WILD_DRAW_FOUR -> {
                    if (amount < 4) throw new IllegalArgumentException("Missing draw four");
                }
                default -> throw new IllegalArgumentException("Not a penalty card");
            }
        }
    }

    /** 接受的是账面惩罚，实际入手张数由后续 Drew 事件给出。 */
    record PenaltyAccepted(int seat, int amount) implements CardEffect {
        public PenaltyAccepted {
            validateSeat(seat);
            validatePenalty(amount);
        }
    }

    /** 开始旋转时仅公布目标，停稳后才公布格号和实际摸牌事件。 */
    record WheelStarted(int source, int target) implements CardEffect {
        public WheelStarted {
            validateRoute(source, target);
        }
    }

    record WheelStopped(int target, int sector) implements CardEffect {
        public WheelStopped {
            validateSeat(target);
            if (!Wheel.validSector(sector)) throw new IllegalArgumentException("Invalid wheel sector");
        }
    }

    enum ShieldUse { ACTIVE, ORDINARY, LIGHTNING }

    record Shielded(int seat, ShieldUse use) implements CardEffect {
        public Shielded {
            validateSeat(seat);
            Objects.requireNonNull(use);
        }
    }

    private static void validateRoute(int source, int target) {
        validateSeat(source);
        validateSeat(target);
        if (source == target) throw new IllegalArgumentException("Expected different seats");
    }

    private static void validatePenalty(int amount) {
        if (!new DrawPenalty(amount).active()) throw new IllegalArgumentException("Empty penalty");
    }
}
