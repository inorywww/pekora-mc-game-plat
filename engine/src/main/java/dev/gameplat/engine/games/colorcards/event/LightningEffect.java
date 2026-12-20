package dev.gameplat.engine.games.colorcards.event;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.LightningPower;

import static dev.gameplat.engine.games.colorcards.event.PublicAction.validateSeat;

/** 雷球按实际经过的席位逐段传递，包括跳过、无牌可出和反转后的回程。 */
public sealed interface LightningEffect extends PublicAction.Event {
    record Passed(int source, int target, boolean clockwise, int power) implements LightningEffect {
        public Passed {
            validateSeat(source);
            validateSeat(target);
            if (source == target) throw new IllegalArgumentException("Expected different seats");
            validatePower(power);
        }
    }

    /** 两个颜色来自同一次服务端判定，威力为判定后的值。 */
    record Checked(int seat, CardColor targetColor, CardColor rolledColor, int powerAfter) implements LightningEffect {
        public Checked {
            validateSeat(seat);
            if (targetColor == null || rolledColor == null || targetColor == CardColor.NONE || rolledColor == CardColor.NONE) {
                throw new IllegalArgumentException("Expected two lightning colors");
            }
            validatePower(powerAfter);
        }

        public boolean hit() {
            return targetColor == rolledColor;
        }
    }

    /** 只在接受雷击时发出。护盾走 Shielded，实际罚摸量由 Drew 表示。 */
    record Accepted(int seat, int power) implements LightningEffect {
        public Accepted {
            validateSeat(seat);
            validatePower(power);
        }
    }

    private static void validatePower(int power) {
        if (!LightningPower.valid(power)) {
            throw new IllegalArgumentException("Invalid lightning power");
        }
    }
}
