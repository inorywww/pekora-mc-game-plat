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
    float sides() { return ease(afterBet() - 555, 330) * (1 - ease(opening(), 150)); }
    float result() { return ease(afterBet() - 2560, 410); }
    float pay() { return ramp(ms - scene.payAt(), PAY); }
    float separation() { return ease(ms - scene.payAt() + 640, 640); }
    float height() { return scene == FOLD ? ease(opening(), 760) : ease(opening() - 120, 680); }
    // 先让金额和未使用的牌退场，再沿已展开的绒面移动。
    float assemble() { return ease(opening() - 130, 585); }
    float handCaption() { return ease(opening() - 715, 195); }
    float handNumber() { return ease(opening() - (scene == FOLD ? 295 : 175), 235); }
    float title() { return ease(opening() - (scene == FOLD ? 315 : 530), 260); }
    float summary() { return ease(opening() - (scene == FOLD ? 485 : 635), 195); }
    float rows() { return ease(opening() - (scene == FOLD ? 580 : 675), 235); }
    float buttons() {
        int start = scene == FOLD ? 765 : 830;
        return ease(opening() - start, EXPAND - start);
    }

    float flip(int seat, int card) {
        // 梭哈时桌上的牌已经亮过，顶部直接接住原有正面。
        if (scene != SPLIT) return scene == FINAL ? 1 : 0;
        return ease(afterBet() - 845 - (seat == scene.viewer ? 0 : 115) - card * 65, 510);
    }
}
