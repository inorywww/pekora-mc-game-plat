package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.common.client.colorcards.tabletop.layout.HandFan;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Cleared;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;

import java.util.List;

/**
 * 同色清空表现编排：附带清除的数字牌仅以牌背先收拢进弃牌堆（不更改旧顶牌，不暴露点数），
 * 清空牌本身延迟起飞并在最后翻面盖顶。
 */
public final class ClearAnimation {
    static final int BACK_FLIGHT_MS = TurnPacing.FULL_EFFECT / 2;
    static final int CLEAR_FLIGHT_MS = TurnPacing.PLAY;

    private ClearAnimation() {}

    /** 只按附带的数字牌分档。牌背与可裁剪的桌心风带共用同一档。 */
    public enum Wind {
        NONE(0, 0), GUST(1.30f, .008f), SPIRAL(2.8f, .028f), TORNADO(5.1f, .048f);

        final float radians;
        final float rise;

        Wind(float radians, float rise) {
            this.radians = radians;
            this.rise = rise;
        }
    }

    public static Wind wind(int extra) {
        if (extra <= 0) return Wind.NONE;
        if (extra <= 2) return Wind.GUST;
        return extra <= 4 ? Wind.SPIRAL : Wind.TORNADO;
    }

    /** 触桌即收风，压平与回弹仍使用清空牌自身的原始进度。 */
    public static float windProgress(int extra, float progress) {
        if (extra <= 0) return 1;
        int lead = sweepLead(extra + 1);
        float touch = (lead + CLEAR_FLIGHT_MS * CardMotion.TOUCH) / duration(extra + 1);
        return Math.max(0, Math.min(1, progress / touch));
    }

    static int sweepLead(int totalRemoved) {
        return TurnPacing.clearLead(totalRemoved);
    }

    public static int duration(int totalRemoved) {
        return sweepLead(totalRemoved) + CLEAR_FLIGHT_MS;
    }

    // 小风卷逐张收。大牌组分成至多四波，波内稍微错开，末张在清空牌触桌前抵达。
    static int launchDelay(int index, int extra) {
        if (extra <= 1) return 0;
        int span = duration(extra + 1) - BACK_FLIGHT_MS - TurnPacing.INTERVAL;
        int waves = Math.min(4, extra);
        int wave = index * waves / extra;
        return Math.round(span * (.75f * wave / (waves - 1) + .25f * index / (extra - 1)));
    }

    public record Transfer(int launched, int backsLanded, boolean clearLanded) {}

    public static Transfer sample(Hand beforeHand, int discardBefore, Played clearCard, Cleared cleared,
                                  PlaybackFrame frame, List<CardFlight> flights) {
        int total = cleared.totalRemoved();
        int extra = total - 1;
        int lead = sweepLead(total);
        int elapsed = frame.elapsedMillis();
        int fanSize = HandFan.forCount(beforeHand.count()).size();
        int lastSlot = fanSize - 1;

        int launched = 0;
        int backsLanded = 0;
        for (int i = 0; i < extra; i++) {
            int age = elapsed - launchDelay(i, extra);
            if (age < 0) continue;
            launched++;
            if (age >= BACK_FLIGHT_MS) {
                backsLanded++;
            } else {
                int slot = fanSize == 0 ? 0 : Math.max(0, lastSlot - (i % fanSize));
                flights.add(CardFlight.clearBack(beforeHand, slot, discardBefore + i + 1,
                        age / (float) BACK_FLIGHT_MS, i, extra));
            }
        }

        boolean clearLanded = false;
        int clearAge = elapsed - lead;
        if (clearAge >= 0) {
            launched++;
            if (clearAge >= CLEAR_FLIGHT_MS) {
                clearLanded = true;
            } else {
                int slot = fanSize == 0 ? 0 : Math.max(0, lastSlot - (extra % fanSize));
                flights.add(CardFlight.play(beforeHand, slot, discardBefore + total,
                        clearCard, clearAge / (float) CLEAR_FLIGHT_MS, 0, 1, false, VictoryTiming.winningPlay(frame)));
            }
        }
        return new Transfer(launched, backsLanded, clearLanded);
    }
}
