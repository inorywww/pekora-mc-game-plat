package dev.gameplat.engine.games.colorcards.view;

import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.TableColors;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** 只向一个接收者发送此快照。终局仅保留席位统计与结算。 */
public record ColorCardsView(UUID roundId, List<Seat> seats, Optional<Table> table,
                             Optional<Personal> personal, Optional<Settlement> settlement) {
    public ColorCardsView {
        seats = List.copyOf(seats);
    }

    public record Seat(int seat, UUID player, int remaining) {}

    public record Table(Card top, TableColors colors, int stockSize, int actingSeat,
                        boolean clockwise, int penalty, int lightningPower, boolean lightningHit,
                        long remainingMillis, boolean paused, PublicTimer timer, Optional<PublicWheel> wheel) {
        public Table(Card top, TableColors colors, int stockSize, int actingSeat, boolean clockwise, int penalty,
                     int lightningPower, boolean lightningHit, long remainingMillis, boolean paused, PublicTimer timer) {
            this(top, colors, stockSize, actingSeat, clockwise, penalty, lightningPower, lightningHit,
                    remainingMillis, paused, timer, Optional.empty());
        }
    }

    public record Personal(int seat, List<Card> hand, Optional<Decision> decision) {
        public Personal {
            hand = List.copyOf(hand);
        }
    }

    /** 动作枚举用于网络编码；保留已废弃的 KEEP 占位以避免后续枚举序号错位。 */
    public enum Action {
        PLAY,
        DRAW,
        @Deprecated KEEP,
        PASS_BONUS,
        CHOOSE_COLOR,
        ACCEPT_LIGHTNING,
        ACCEPT_PENALTY,
        // 无牌可出且无法补牌时仅可过牌。
        PASS_EMPTY,
        // 被跳过时不出牌、不补牌，只提前结束这次公开等待。
        CONFIRM_SKIP
    }

    public record Token(UUID roundId, long number, int seat) {}

    /** playable 是可作为首张打出的牌，只有普通出牌可以继续选组合。 */
    public record Decision(Token token, Set<Action> actions, List<Card> playable,
                           boolean combinationsAllowed, List<CardColor> colorChoices) {
        public Decision {
            actions = Set.copyOf(actions);
            playable = List.copyOf(playable);
            colorChoices = List.copyOf(colorChoices);
        }

        /** 仅本席可提前点击唯一动作，对手只看到标准回合时限。 */
        public boolean automatic() {
            if (!playable.isEmpty() || actions.size() != 1) return false;
            return switch (actions.iterator().next()) {
                case DRAW, PASS_EMPTY, CONFIRM_SKIP, PASS_BONUS, ACCEPT_PENALTY, ACCEPT_LIGHTNING -> true;
                case PLAY, CHOOSE_COLOR, KEEP -> false;
            };
        }
    }
}
