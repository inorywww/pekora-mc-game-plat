package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.CardTiming;
import dev.gameplat.engine.games.doudizhu.rules.PlayKind;

/** 服务端展示时钟、读档上限和客户端动效共用毫秒数。决策时限由 Phase 单独定义。 */
public final class RoundTiming {
    public static final int DEAL_MS = CardTiming.EFFECT_MS;
    public static final int LANDLORD_MS = CardTiming.FEEDBACK_MS;
    public static final int REVEAL_MS = CardTiming.REVEAL_MS;
    public static final int SHOW_DOUBLES_MS = CardTiming.EFFECT_MS;
    public static final int PASS_MS = CardTiming.FEEDBACK_MS;
    public static final int FINISH_MS = CardTiming.EFFECT_MS;

    static final int REDEAL_MS = CardTiming.EFFECT_MS;
    static final int AUTO_PASS_MS = CardTiming.AUTO_ACTION_MS;

    private RoundTiming() {}

    public static int bidMillis(Action action) {
        return switch (action) {
            case CALL, ROB, DECLINE_CALL, DECLINE_ROB -> CardTiming.FEEDBACK_MS;
            default -> throw new IllegalArgumentException("Not a bid");
        };
    }

    // 仅用于非末手。末手无论牌型，都只播放一次结算过渡。
    public static int playMillis(PlayKind kind) {
        return switch (kind) {
            case BOMB, ROCKET -> CardTiming.EFFECT_MS;
            default -> CardTiming.FEEDBACK_MS;
        };
    }
}
