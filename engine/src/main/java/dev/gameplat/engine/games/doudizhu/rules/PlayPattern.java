package dev.gameplat.engine.games.doudizhu.rules;

import dev.gameplat.engine.games.doudizhu.cards.Rank;

import java.util.Objects;

/** high 是主体最高点数，groups 是主体连续点数个数。花色、翅膀大小和牌的输入顺序不参与比较。 */
public record PlayPattern(PlayKind kind, Rank high, int groups) {
    public PlayPattern {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(high);
        if (!kind.acceptsLength(groups) || high.ordinal() + 1 < groups
                || high.compareTo(kind.highestAllowed()) > 0
                || (kind == PlayKind.ROCKET && high != Rank.BIG_JOKER)) {
            throw new IllegalArgumentException("Invalid play pattern: " + kind + " " + high + " " + groups);
        }
    }

    public int cardCount() {
        return groups * kind.cardsPerGroup();
    }

    public boolean isBomb() {
        return kind == PlayKind.BOMB || kind == PlayKind.ROCKET;
    }

    public boolean beats(PlayPattern target) {
        if (kind == target.kind) return groups == target.groups && high.compareTo(target.high) > 0;
        return kind == PlayKind.ROCKET || (kind == PlayKind.BOMB && !target.isBomb());
    }
}
