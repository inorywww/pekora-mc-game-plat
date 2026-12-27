package dev.gameplat.common.client.colorcards.audio;

import javax.annotation.Nullable;

/** 只合并本机手势，不排队。一次快划用一段连续纸声，停下来再拨才重新起音。 */
final class GestureSounds {
    private long lastHover;
    private long lastFlick;
    private long lastPetal;
    private long strongUntil;
    private int variation;

    GestureSounds() {
        reset();
    }

    void reset() {
        lastHover = lastFlick = lastPetal = -1000;
        strongUntil = 0;
        variation = 0;
    }

    @Nullable CardCue accept(CardCue cue, long now) {
        if (!cue.gesture) throw new IllegalArgumentException("Not a local gesture");
        switch (cue) {
            case HOVER -> {
                boolean fast = now - lastHover < 95;
                lastHover = now;
                if (now < strongUntil || now - lastFlick < 240) return null;
                if (fast) {
                    lastFlick = now;
                    return CardCue.RIFFLE;
                }
            }
            case PETAL -> {
                if (now - lastPetal < 65 || now < strongUntil) return null;
                lastPetal = now;
            }
            case SETTLE -> {
                if (now < strongUntil) return null;
            }
            default -> strongUntil = now + 95;
        }
        return cue;
    }

    float nextPitch(CardCue cue) {
        return switch (cue) {
            case HOVER, RIFFLE, SELECT, DESELECT -> CardCue.pitch(variation++);
            default -> 1;
        };
    }
}
