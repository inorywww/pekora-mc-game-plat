package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

/** 一次落点的余波。即使已经转入下一个效果也只读其时间，不延长操作或占用播放队列。 */
public record PileImpact(int ageMillis, float strength, boolean leaves, CardColor clearColor) {
    public static final int LIFE = 165;
    public static final PileImpact NONE = new PileImpact(LIFE, 0, false, CardColor.NONE);

    public static PileImpact at(int age, int index, int total, boolean heavy) {
        if (age < 0 || age >= LIFE) return NONE;
        boolean last = index + 1 == total;
        float weight = last ? (total > 1 || heavy ? 1f : .78f) : .36f + .09f * index;
        return new PileImpact(age, weight, last && total > 1, CardColor.NONE);
    }

    /** 余波只继承当次触桌的颜色，不由后续弃牌堆顶或仍在显示的减牌提示推断。 */
    public static PileImpact contact(int age, int index, int groupSize, PublicAction.Played play,
                                     PublicAction.Event tail) {
        if (tail instanceof PublicAction.Cleared clear) {
            if (clear.totalRemoved() <= 1) return at(age, 0, 1, true);
            return age < 0 || age >= LIFE ? NONE : new PileImpact(age, 1, false, play.color());
        }
        return at(age, index, groupSize, play.kind() != CardKind.NUMBER);
    }

    public PileImpact atAge(int age) {
        if (this == NONE || age < 0 || age >= LIFE) return NONE;
        return new PileImpact(age, strength, leaves, clearColor);
    }

    public static PileImpact sample(PlaybackFrame frame) {
        if (!(frame.events().get(0) instanceof PublicAction.Played card)) return NONE;
        var tail = frame.events().get(frame.eventCount() - 1);
        int count = tail instanceof PublicAction.Cleared ? 1 : frame.eventCount();
        for (int i = count - 1; i >= 0; i--) {
            int age = Math.round((frame.launchProgress(i) - CardMotion.TOUCH) * TurnPacing.PLAY);
            if (age >= 0) return contact(age, i, count, card, tail);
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
