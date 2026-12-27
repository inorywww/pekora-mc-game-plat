package dev.gameplat.common.client.colorcards.tabletop.weather;

import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;

/** 主线程只记录本席已经看到的落雷。发牌和下一次操作都可以与天空消散重叠。 */
final class StormRecovery {
    static final int DURATION_MS = 1750;
    private Key key;
    private int seat;
    private long started;
    private float power;

    void clear() {
        key = null;
    }

    StormSky sample(Key current, int viewer, TabletopScene scene, long now, long strikeAge) {
        var sky = StormSky.sample(scene);
        if (scene.lightningStrike().isPresent()) {
            key = current;
            seat = viewer;
            // 复闪可能跨过发牌或洗牌，不能以新片段的首帧重新计时。
            long age = scene.lightningStrike().get().ageMillis();
            started = now - (age < 0 ? strikeAge : age);
            power = sky.power();
        } else if (scene.lightning().isPresent()) {
            // 新闪电第一帧即使可见度为零，也应立即取代上一团云。
            clear();
            return sky;
        }
        if (key == null) return StormSky.CLEAR;
        long age = now - started;
        if (!key.equals(current) || seat != viewer || age < 0 || age >= DURATION_MS) {
            clear();
            return StormSky.CLEAR;
        }
        // 公共落雷帧结束后只留天色与轻风，不延长或补播闪光和雷声。
        float visibility = 1 - StormSky.ease((float) age / DURATION_MS);
        return StormSky.of(power, sky.gather(), sky.flash(), visibility);
    }
}
