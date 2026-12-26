package dev.gameplat.engine.games.colorcards.view;

import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.rules.LightningPower;

import java.util.Objects;
import java.util.Optional;

/** 只保留需要持续显示的回合信息。暂停可与准备期并存，世界桌面不逐帧同步倒计时。 */
public record PublicTurn(int seat, boolean preparing, boolean clockwise, int penalty, Optional<Bolt> bolt,
                         int transitionMillis, Optional<PublicWheel> wheel) {
    public PublicTurn(int seat, boolean preparing, boolean clockwise, int penalty, Optional<Bolt> bolt,
                      int transitionMillis) {
        this(seat, preparing, clockwise, penalty, bolt, transitionMillis, Optional.empty());
    }

    public PublicTurn(int seat, boolean preparing, boolean clockwise, int penalty, Optional<Bolt> bolt) {
        this(seat, preparing, clockwise, penalty, bolt, 0);
    }

    // 雷球和普通惩罚都属于当前逻辑席位。两者并存时，hit 表示正在先处理雷击。
    public record Bolt(int power, CardColor targetColor, boolean hit) {
        public Bolt {
            if (!LightningPower.valid(power)
                    || targetColor == null || targetColor == CardColor.NONE) {
                throw new IllegalArgumentException("Invalid public lightning state");
            }
        }
    }

    public PublicTurn {
        PublicAction.validateSeat(seat);
        Objects.requireNonNull(bolt);
        Objects.requireNonNull(wheel);
        boolean penalized = new DrawPenalty(penalty).active();
        if (transitionMillis < 0 || transitionMillis > TurnPacing.MAX || (preparing && transitionMillis != 0)) {
            throw new IllegalArgumentException("Invalid transition duration");
        }
        if (preparing && (penalized || !clockwise || bolt.isPresent())) {
            throw new IllegalArgumentException("Unresolved opening cannot carry active effects");
        }
    }
}
