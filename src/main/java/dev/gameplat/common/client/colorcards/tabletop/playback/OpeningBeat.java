package dev.gameplat.common.client.colorcards.tabletop.playback;

/** 新局发牌的公开时钟，不带任何牌面和座位信息。 */
public record OpeningBeat(int elapsedMillis, int launched, int total, int revealAtMillis) {}
