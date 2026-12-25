package dev.gameplat.engine.games.doudizhu.round;

/** 由逻辑席位发出的意图。PLAY 另需提交实际选中的实体牌。 */
public enum Action {
    CALL, DECLINE_CALL, ROB, DECLINE_ROB, DOUBLE, DECLINE_DOUBLE, PLAY, PASS
}
