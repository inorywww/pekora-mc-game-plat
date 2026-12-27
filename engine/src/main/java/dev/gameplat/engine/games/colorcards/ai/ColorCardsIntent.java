package dev.gameplat.engine.games.colorcards.ai;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;

import java.util.List;
import java.util.Objects;

/** 策略不能指定桌、局、席位或窗口，均由服务端在提交时补齐。 */
public sealed interface ColorCardsIntent {
    record Play(List<String> cardIds) implements ColorCardsIntent {
        public Play {
            cardIds = List.copyOf(cardIds);
        }
    }

    record ChooseColor(CardColor color) implements ColorCardsIntent {
        public ChooseColor {
            Objects.requireNonNull(color);
        }
    }

    record Simple(Action action) implements ColorCardsIntent {
        public Simple {
            switch (action) {
                case DRAW, PASS_BONUS, PASS_EMPTY, CONFIRM_SKIP, ACCEPT_LIGHTNING, ACCEPT_PENALTY -> {}
                default -> throw new IllegalArgumentException("Expected a simple action");
            }
        }
    }
}
