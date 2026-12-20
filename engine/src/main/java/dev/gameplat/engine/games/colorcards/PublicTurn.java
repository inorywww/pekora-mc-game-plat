package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;

import java.util.Objects;
import java.util.Optional;

/** 只保留需要持续显示的回合信息。暂停可与准备期并存，世界桌面不逐帧同步倒计时。 */
public record PublicTurn(int seat, boolean preparing, boolean clockwise, int penalty, Optional<Bolt> bolt) {
    // 雷球和普通惩罚都属于当前逻辑席位。两者并存时，hit 表示正在先处理雷击。
    public record Bolt(int power, CardColor targetColor, boolean hit) {
        public Bolt {
            if (power < Lightning.INITIAL_POWER || power > Lightning.MAX_POWER
                    || targetColor == null || targetColor == CardColor.NONE) {
                throw new IllegalArgumentException("Invalid public lightning state");
            }
        }
    }

    public PublicTurn {
        PublicAction.validateSeat(seat);
        Objects.requireNonNull(bolt);
        boolean penalized = new DrawPenalty(penalty).active();
        if (preparing && (penalized || !clockwise || bolt.isPresent())) {
            throw new IllegalArgumentException("Unresolved opening cannot carry active effects");
        }
    }

    static Optional<PublicTurn> from(ColorCardsRound round) {
        // 获胜时场上可能仍有未触发的闪电，结算画面不能继续展示它。
        if (round.isSettled()) return Optional.empty();
        Optional<Bolt> bolt = round.lightningPower() == 0 ? Optional.empty()
                : Optional.of(new Bolt(round.lightningPower(), round.colors().lightning(), round.awaitingLightning()));
        return Optional.of(new PublicTurn(round.turn().seat(), round.preparing(), round.clockwise(),
                round.penaltyAmount(), bolt));
    }
}
