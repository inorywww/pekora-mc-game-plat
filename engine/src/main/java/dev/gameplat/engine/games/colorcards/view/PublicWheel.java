package dev.gameplat.engine.games.colorcards.view;

import dev.gameplat.engine.CardTiming;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.LightningPower;
import dev.gameplat.engine.games.colorcards.rules.Wheel;

import java.util.Objects;

/** 可独立恢复的公开阶段。turnId 固定在出牌回合，传汽水时不会随换席改变。 */
public record PublicWheel(long turnId, int source, int target, Stage stage, int elapsedMillis,
                          int sector, int power, CardColor rolled) {
    public enum Stage {
        SPIN, BRAKE, DEAL, PASS, SODA;

        public boolean spinning() {
            return this == SPIN || this == BRAKE;
        }

        public int durationMillis() {
            return switch (this) {
                case SPIN -> CardTiming.EFFECT_MS;
                case DEAL -> 1_500;
                case BRAKE, PASS, SODA -> CardTiming.FEEDBACK_MS;
            };
        }
    }

    public PublicWheel {
        PublicAction.validateSeat(source);
        PublicAction.validateSeat(target);
        Objects.requireNonNull(stage);
        Objects.requireNonNull(rolled);
        if (turnId < 1 || source == target || elapsedMillis < 0 || elapsedMillis > stage.durationMillis()) {
            throw new IllegalArgumentException("Invalid wheel turn or time");
        }
        if (stage == Stage.SPIN ? sector != -1 : !Wheel.validSector(sector)) {
            throw new IllegalArgumentException("Invalid or premature wheel result");
        }
        boolean bottle = stage == Stage.PASS || stage == Stage.SODA;
        if ((power != 0 || bottle) && !LightningPower.valid(power)
                || (stage == Stage.SODA) != (rolled != CardColor.NONE)) {
            throw new IllegalArgumentException("Invalid wheel soda result");
        }
    }

    public int durationMillis() {
        return stage.durationMillis();
    }

    public int actingSeat() {
        return stage.spinning() || stage == Stage.DEAL ? source : target;
    }

    public PublicWheel withElapsed(int millis) {
        return millis == elapsedMillis ? this : new PublicWheel(turnId, source, target, stage, millis, sector, power, rolled);
    }
}
