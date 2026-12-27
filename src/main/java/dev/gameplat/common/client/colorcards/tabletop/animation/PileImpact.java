package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

/** 一次落点的余波。即使已经转入下一个效果也只读其时间，不延长操作或占用播放队列。 */
public record PileImpact(int ageMillis, float strength, boolean leaves) {
    public static final int LIFE = 165;
    public static final PileImpact NONE = new PileImpact(LIFE, 0, false);

    public static PileImpact at(int age, int index, int total, boolean heavy) {
        if (age < 0 || age >= LIFE) return NONE;
        boolean last = index + 1 == total;
        float weight = last ? (total > 1 || heavy ? 1f : .78f) : .36f + .09f * index;
        return new PileImpact(age, weight, last && total > 1);
    }

    public static PileImpact sample(PlaybackFrame frame) {
        if (!(frame.events().get(0) instanceof PublicAction.Played card)) return NONE;
        int count = frame.events().get(frame.eventCount() - 1) instanceof PublicAction.Cleared ? 1 : frame.eventCount();
        for (int i = count - 1; i >= 0; i--) {
            int age = Math.round((frame.launchProgress(i) - CardMotion.TOUCH) * TurnPacing.PLAY);
            if (age >= 0) return at(age, i, count, card.kind() != CardKind.NUMBER);
        }
        return NONE;
    }

    public float press() {
        if (ageMillis >= 90) return 0;
        float t = ageMillis / 90f;
        return strength * (float) Math.sin(t * Math.PI * 1.6) * (1 - t) * 1.6f;
    }

    public float progress() {
        return ageMillis / (float) LIFE;
    }
}
