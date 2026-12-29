package dev.gameplat.common.client.texasholdem.showdown;

/** 从亮牌位到结算栏。绕行的牌从下方越过其他牌，起止点与速度均连续。 */
public record CardFlight(float from, float fromY, float width, int to, boolean hole, float bend, float lift) {
    public float x(float p) {
        return from + (to - from) * p + bend * 4 * p * (1 - p);
    }

    public float y(float p) {
        float arc = 4 * p * (1 - p);
        return fromY + (46 - fromY) * p + lift * (lift > 2 ? arc * (2 - arc) : arc);
    }

    public float size(float p) { return width + (24 - width) * p; }

    public static CardFlight straight(int x, int y, int width, int slot, boolean hole, int overtake) {
        // 与确认原型相同，底牌从左跨过四张公共牌，或河牌从右移入两张高牌之间。
        float bend = overtake > 0 ? 64 : overtake < 0 ? -46 : 0;
        return new CardFlight(x, y, width, 398 + slot * 26, hole, bend, overtake != 0 ? 58 : hole ? 2 : -8);
    }
}
