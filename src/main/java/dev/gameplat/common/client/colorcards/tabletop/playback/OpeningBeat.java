package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.client.animation.DealTiming;

/** 新局发牌的公开时钟，不带任何牌面和座位信息。 */
public record OpeningBeat(int elapsedMillis, DealTiming timing) {
    public int revealAtMillis() {
        return timing.lastArrival();
    }
}
