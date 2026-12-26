package dev.gameplat.engine.games.doudizhu.ai;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;

import java.util.List;
import java.util.Objects;

/** 策略只选动作与实体牌，席位和窗口由服务端附加。 */
public record DoudizhuIntent(Action action, List<PokerCard> cards) {
    public DoudizhuIntent {
        Objects.requireNonNull(action);
        cards = List.copyOf(cards);
    }

    public DoudizhuIntent(Action action) {
        this(action, List.of());
    }
}
