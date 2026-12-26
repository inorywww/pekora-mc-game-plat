package dev.gameplat.engine.games.doudizhu.ai;

import dev.gameplat.engine.control.SeatControl.ComputerRole;
import dev.gameplat.engine.games.doudizhu.round.Action;

import java.util.Objects;
import java.util.Random;
import java.util.function.Function;

/** 每席独立判断。已锁定的选择和强制地主都由牌局处理，不给策略开放第二次选择。 */
public final class DoudizhuStrategy implements Function<DoudizhuInput, DoudizhuIntent> {
    private final ComputerRole role;
    private final Random random;

    public DoudizhuStrategy(ComputerRole role, long seed) {
        this.role = Objects.requireNonNull(role);
        this.random = new Random(seed);
    }

    @Override
    public DoudizhuIntent apply(DoudizhuInput input) {
        return switch (input.phase()) {
            case CALL -> bid(input, Action.DECLINE_CALL);
            case ROB -> bid(input, Action.DECLINE_ROB);
            case DOUBLE -> bid(input, Action.DECLINE_DOUBLE);
            case LEAD, FOLLOW -> PokerPlay.choose(input, random);
            default -> throw new IllegalArgumentException("No strategy decision in " + input.phase());
        };
    }

    private DoudizhuIntent bid(DoudizhuInput input, Action decline) {
        return role == ComputerRole.DISCONNECTED_PLAYER
                ? new DoudizhuIntent(decline) : PokerBidding.choose(input, random);
    }
}
