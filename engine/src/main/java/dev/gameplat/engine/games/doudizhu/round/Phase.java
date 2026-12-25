package dev.gameplat.engine.games.doudizhu.round;

/** 规则时钟驱动的决策与展示阶段。客户端动画不参与状态推进。 */
public enum Phase {
    DEAL, CALL, ROB, SHOW_BID, REDEAL, LANDLORD, REVEAL, DOUBLE, SHOW_DOUBLES,
    LEAD, FOLLOW, PLAY_PAUSE, AUTO_PASS, FINISH, SETTLED;

    public boolean isDecision() {
        return switch (this) {
            case CALL, ROB, DOUBLE, LEAD, FOLLOW -> true;
            default -> false;
        };
    }
}
