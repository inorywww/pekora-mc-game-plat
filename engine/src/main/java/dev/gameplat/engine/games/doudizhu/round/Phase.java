package dev.gameplat.engine.games.doudizhu.round;

/** 规则时钟驱动的决策与展示阶段。客户端动画不参与状态推进。 */
public enum Phase {
    DEAL, CALL, ROB, SHOW_BID, REDEAL, LANDLORD, REVEAL, DOUBLE, SHOW_DOUBLES,
    LEAD, FOLLOW, PLAY_PAUSE, AUTO_PASS, FINISH, SETTLED;

    public boolean isDecision() {
        return decisionSeconds(false) > 0;
    }

    /** 发起决策、读档校验和客户端进度条共用同一时限。展示不占用操作时间。 */
    public int decisionSeconds(boolean openingLead) {
        return switch (this) {
            case CALL -> 18;
            case ROB, DOUBLE -> 16;
            case LEAD -> openingLead ? 60 : 45;
            case FOLLOW -> 40;
            // 无解时只可点「不要」。对外仍按 FOLLOW 计算公开时限。
            case AUTO_PASS -> RoundTiming.AUTO_PASS_MS / 1_000;
            default -> 0;
        };
    }
}
