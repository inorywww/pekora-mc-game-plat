package dev.gameplat.scene.holdem;

import dev.gameplat.common.client.texasholdem.showdown.ShowdownMotion;
import dev.gameplat.engine.games.texasholdem.HandResult;

import static dev.gameplat.scene.holdem.SettlementScene.*;

/** 预览共用同一时间轴。所有位置由当前时刻直接求出，慢帧不延迟下个阶段。 */
record SettlementMotion(SettlementScene scene, int ms) implements ShowdownMotion {
    static final int PAY = HandResult.PAYOUT_MILLIS;
    static final int EXPAND = HandResult.PANEL_MILLIS;

    static float ramp(int elapsed, int duration) {
        return Math.max(0, Math.min(1, (float) elapsed / duration));
    }

    static float ease(int elapsed, int duration) {
        return ShowdownMotion.ease(elapsed, duration);
    }

    public int afterBet() { return ms - scene.endBetAt(); }
    public int opening() { return ms - (scene.readAt() - EXPAND); }
    public boolean fold() { return scene == FOLD; }
    float pay() { return ramp(ms - scene.payAt(), PAY); }
    float separation() { return ease(ms - scene.payAt() + 640, 640); }

    float flip(int seat, int card) {
        if (scene != SPLIT) return scene == FINAL ? 1 : 0;
        return turn(seat == scene.viewer, card);
    }
}
