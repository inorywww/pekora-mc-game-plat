package dev.gameplat.scene.holdem;

import static dev.gameplat.scene.holdem.SettlementScene.*;

/** 预览共用同一时间轴。所有位置由当前时刻直接求出，慢帧不延迟下个阶段。 */
record SettlementMotion(SettlementScene scene, int ms) {
    static final int PAY = 1050;
    static final int EXPAND = 940;

    static float ramp(int elapsed, int duration) {
        return Math.max(0, Math.min(1, (float) elapsed / duration));
    }

    static float ease(int elapsed, int duration) {
        float p = ramp(elapsed, duration);
        return p * p * (3 - 2 * p);
    }

    int afterBet() { return ms - scene.endBetAt(); }
    int opening() { return ms - (scene.readAt() - EXPAND); }
    float widen() { return ease(afterBet(), 700); }
    float sides() { return ease(afterBet() - 555, 330) * (1 - ease(opening(), 210)); }
    float result() { return ease(afterBet() - 2560, 410); }
    float pay() { return ramp(ms - scene.payAt(), PAY); }
    float separation() { return ease(ms - scene.payAt() + 640, 640); }
    float height() { return scene == FOLD ? ease(opening(), 760) : ease(opening() - 140, 660); }
    float boardMove() { return ease(opening() - 180, 425); }
    float boardCaption() { return ease(opening() - 605, 205); }
    float handNumber() { return ease(opening() - (scene == FOLD ? 295 : 175), 235); }
    float title() { return ease(opening() - (scene == FOLD ? 315 : 440), 260); }
    float summary() { return ease(opening() - 485, 255); }
    float rows() { return ease(opening() - 580, 275); }
    float buttons() { return ease(opening() - 765, EXPAND - 765); }

    float flip(int seat, int card) {
        // 梭哈时桌上的牌已经亮过，顶部直接接住原有正面。
        if (scene != SPLIT) return scene == FINAL ? 1 : 0;
        return ease(afterBet() - 845 - (seat == scene.viewer ? 0 : 115) - card * 65, 510);
    }
}
