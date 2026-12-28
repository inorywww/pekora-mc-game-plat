package dev.gameplat.common.client.animation;

/** 单次发牌、单个消费者的起飞事件。画面可以反复采样，声音等一次性反馈只能领一次。 */
public final class DealEvents {
    private int consumed;

    public boolean poll(DealTiming timing, long elapsed, int maxDelayMillis) {
        int launched = timing.launched(elapsed);
        if (launched <= consumed) return false;
        // 跨过多批时只看最新一批。过期和静音也推进游标，不在下一刻追补。
        consumed = launched;
        return elapsed - timing.launch(launched - 1) <= maxDelayMillis;
    }
}
