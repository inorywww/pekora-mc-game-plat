package dev.gameplat.engine.games.colorcards;

/** 一次请求可能连续推进多个席位，按实际入手事件统计，不暴露牌面。 */
@FunctionalInterface
interface DrawObserver {
    enum Cause { VOLUNTARY, FORCED, TIMEOUT, ORDINARY, LIGHTNING, WHEEL }

    DrawObserver NONE = (cause, count, handSize) -> {};

    void received(Cause cause, int count, int handSize);
}
