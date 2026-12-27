package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.AnnounceNotice;
import dev.gameplat.common.client.effect.LastCardMarker;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** 每席只保留最近一次报单。操作动画队列收束或下一席开始出牌，都不能提前结束提示。 */
final class LastCardTimeline {
    private record Event(int chair, Optional<UUID> operator, long start) {}
    private final Map<Integer, Event> events = new HashMap<>();

    void clear() {
        events.clear();
    }

    void record(ColorCardsTabletop view, int seat, long start) {
        for (var hand : view.hands()) {
            if (hand.seat() == seat) {
                events.put(seat, new Event(hand.chairIndex(), hand.operator(), start));
                return;
            }
        }
    }

    long age(Hand hand, long now) {
        var event = events.get(hand.seat());
        if (event == null || event.chair() != hand.chairIndex() || !event.operator().equals(hand.operator())) {
            return LastCardMarker.STEADY;
        }
        return now - event.start();
    }

    // 旧牌背折角只播放最近一席的动作。立牌与 HUD 独立按各席的时间采样。
    Optional<AnnounceNotice> latest(long now) {
        Event newest = null;
        for (var event : events.values()) {
            if (event.start() <= now && (newest == null || event.start() > newest.start())) newest = event;
        }
        if (newest == null || now - newest.start() >= LastCardMarker.NOTICE_MS) return Optional.empty();
        var marker = new LastCardMarker(now - newest.start());
        return Optional.of(new AnnounceNotice(newest.chair(), marker.alpha(), marker.age()));
    }
}
