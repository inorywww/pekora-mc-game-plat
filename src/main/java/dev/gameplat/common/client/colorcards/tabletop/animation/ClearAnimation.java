package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.common.client.colorcards.tabletop.layout.HandFan;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Cleared;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;

import java.util.List;

/**
 * 同色清空表现编排：附带清除的数字牌仅以牌背先收拢进弃牌堆（不更改旧顶牌，不暴露点数），
 * 清空牌本身延迟起飞并在最后翻面盖顶。
 */
public final class ClearAnimation {
    static final int BACK_FLIGHT_MS = 220;
    static final int CLEAR_FLIGHT_MS = 300;

    private ClearAnimation() {}

    static int sweepLead(int totalRemoved) {
        int extra = Math.max(0, totalRemoved - 1);
        if (extra == 0) return 0;
        if (extra == 1) return 80;
        return Math.min(260, 80 + (extra - 1) * 35);
    }

    public static int duration(int totalRemoved) {
        return sweepLead(totalRemoved) + CLEAR_FLIGHT_MS;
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
            int delay = extra == 1 ? 0 : Math.round(i * (lead - 40) / (float) (extra - 1));
            int age = elapsed - delay;
            if (age < 0) continue;
            launched++;
            if (age >= BACK_FLIGHT_MS) {
                backsLanded++;
            } else {
                int slot = fanSize == 0 ? 0 : Math.max(0, lastSlot - (i % fanSize));
                flights.add(CardFlight.clearBack(beforeHand, slot, discardBefore + i + 1,
                        age / (float) BACK_FLIGHT_MS));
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
                        clearCard, clearAge / (float) CLEAR_FLIGHT_MS));
            }
        }
        return new Transfer(launched, backsLanded, clearLanded);
    }
}
