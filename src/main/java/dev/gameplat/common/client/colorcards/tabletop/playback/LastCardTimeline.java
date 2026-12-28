package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.client.animation.LastCardEvent;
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
    private final Map<Integer, LastCardEvent<Optional<UUID>>> events = new HashMap<>();

    // 不能只在绘制时隐藏旧提示，否则同一操作者短时间归位会重播。张数仍按实际落点判断。
    void retainBindings(ColorCardsTabletop view) {
        events.entrySet().removeIf(entry -> view.hands().stream().noneMatch(hand ->
                hand.seat() == entry.getKey() && entry.getValue().matches(hand.chairIndex(), hand.operator())));
    }

    void clear() {
        events.clear();
    }

    void record(ColorCardsTabletop view, int seat, long start) {
        for (var hand : view.hands()) {
            if (hand.seat() == seat) {
                events.put(seat, new LastCardEvent<>(hand.chairIndex(), hand.operator(), start, start));
                return;
            }
        }
    }

    long age(Hand hand, long now) {
        var event = events.get(hand.seat());
        if (event == null || !event.matches(hand.chairIndex(), hand.operator())) {
            return LastCardMarker.STEADY;
        }
        return event.age(now);
    }

    // 旧牌背折角只播放最近一席的动作。立牌与 HUD 独立按各席的时间采样。
    Optional<AnnounceNotice> latest(long now) {
        LastCardEvent<Optional<UUID>> newest = null;
        for (var event : events.values()) {
            if (event.landed() <= now && (newest == null || event.landed() > newest.landed())) newest = event;
        }
        if (newest == null || newest.age(now) >= LastCardMarker.NOTICE_MS) return Optional.empty();
        var marker = new LastCardMarker(newest.age(now));
        return Optional.of(new AnnounceNotice(newest.chair(), marker.alpha(), marker.age()));
    }
}
