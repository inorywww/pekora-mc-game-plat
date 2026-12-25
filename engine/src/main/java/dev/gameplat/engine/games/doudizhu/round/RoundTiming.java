package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.rules.PlayKind;

/** 服务端展示时钟、读档上限和客户端动效共用毫秒数。决策时限由 Phase 单独定义。 */
public final class RoundTiming {
    public static final int DEAL_MS = 1_500;
    public static final int LANDLORD_MS = 1_000;
    public static final int REVEAL_MS = 3_000;
    public static final int SHOW_DOUBLES_MS = 1_500;
    public static final int PASS_MS = 1_000;
    public static final int FINISH_MS = 1_500;

    static final int REDEAL_MS = 2_000;
    static final int AUTO_PASS_MS = 2_000;
    static final int SECOND_AUTO_PASS_MS = 1_000;

    private RoundTiming() {}

    public static int bidMillis(Action action) {
        return switch (action) {
            case CALL -> 800;
            case ROB -> 1_000;
            case DECLINE_CALL, DECLINE_ROB -> 600;
            default -> throw new IllegalArgumentException("Not a bid");
        };
    }

    // 仅用于非末手。末手无论牌型，都只播放一次结算过渡。
    public static int playMillis(PlayKind kind) {
        return switch (kind) {
            case BOMB -> 2_000;
            case ROCKET -> 2_500;
            default -> 1_000;
        };
    }
}
