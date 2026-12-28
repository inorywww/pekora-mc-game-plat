package dev.gameplat.common.client.animation;

/** 以一次发牌为零点。每批可以是一张或多张，桌面、手牌和音效共用整数毫秒边界。 */
public record DealTiming(int batches, int delayMillis, int intervalMillis, int flightMillis) {
    public DealTiming {
        if (batches < 1 || delayMillis < 0 || intervalMillis <= 0 || flightMillis <= 0
                || delayMillis + (batches - 1L) * intervalMillis + flightMillis > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid deal timing");
        }
    }

    public int launch(int index) {
        if (index < 0 || index >= batches) throw new IndexOutOfBoundsException(index);
        return delayMillis + index * intervalMillis;
    }

    public int lastArrival() {
        return launch(batches - 1) + flightMillis;
    }

    public int launched(long elapsed) {
        if (elapsed < delayMillis) return 0;
        return 1 + (int) Math.min(batches - 1, (elapsed - delayMillis) / intervalMillis);
    }

    public int landed(long elapsed) {
        return elapsed < flightMillis ? 0 : launched(elapsed - flightMillis);
    }

    public float progress(int index, long elapsed) {
        int start = launch(index);
        if (elapsed <= start) return 0;
        return Math.min(1, (elapsed - start) / (float) flightMillis);
    }
}
