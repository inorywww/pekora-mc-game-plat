package dev.gameplat.common.client.texasholdem.showdown;

import static dev.gameplat.engine.games.texasholdem.HandResult.PANEL_MILLIS;

/** 同框亮牌与结算的共同时间轴。原型传入样本时刻，联机从服务端剩余时间定位。 */
public interface ShowdownMotion {
    record At(int afterBet, int opening, boolean fold) implements ShowdownMotion {}

    int afterBet();
    int opening();
    boolean fold();

    static float ease(int elapsed, int duration) {
        float p = Math.max(0, Math.min(1, (float) elapsed / duration));
        return p * p * (3 - 2 * p);
    }

    default float widen() { return ease(afterBet(), 700); }
    default float sides() { return ease(afterBet() - 555, 330) * clear(); }
    default float clear() { return 1 - ease(opening(), 150); }
    default float result() { return ease(afterBet() - 2560, 410); }
    default float height() { return fold() ? ease(opening(), 760) : ease(opening() - 120, 680); }
    // 未使用的牌与金额先退场，再从原位将五张牌重排到右上角。
    default float assemble() { return ease(opening() - 130, 585); }
    default float handCaption() { return ease(opening() - 715, 195); }
    default float handNumber() { return ease(opening() - (fold() ? 295 : 175), 235); }
    default float title() { return ease(opening() - (fold() ? 315 : 530), 260); }
    default float summary() { return ease(opening() - (fold() ? 485 : 635), 195); }
    default float rows() { return ease(opening() - (fold() ? 580 : 675), 235); }

    default float buttons() {
        int start = fold() ? 765 : 830;
        return ease(opening() - start, PANEL_MILLIS - start);
    }

    default float turn(boolean self, int card) {
        return ease(afterBet() - 845 - (self ? 0 : 115) - card * 65, 510);
    }
}
