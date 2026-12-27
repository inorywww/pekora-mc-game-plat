package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.colorcards.audio.TableSounds.Tone;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningCheck;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.SkipEffect;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

import javax.annotation.Nullable;

/** 与公开牌效共用帧进度。压缩时不按固定毫秒排队，也不根据客户端手牌推断反制或接受。 */
record EffectBeat(float progress, Tone tone) {
    @Nullable
    static EffectBeat of(PublicAction.Event event, PlaybackFrame frame) {
        if (event instanceof LightningEffect.Checked check && !check.hit()) {
            return new EffectBeat(LightningCheck.REVEAL, new Tone(CardCue.FIZZLE));
        }
        if (event instanceof CardEffect.Skipped) {
            return new EffectBeat(SkipEffect.STAMP, new Tone(CardCue.STAMP));
        }
        if (event instanceof CardEffect.Reversed reverse && reverse.defense()) {
            return new EffectBeat(0, frame.penaltyHighlight() ? new Tone(CardCue.COMPRESS, 1, .94f)
                    : new Tone(CardCue.COMPRESS, .8f, 1.04f));
        }
        if (event instanceof CardEffect.PenaltyAccepted) {
            return new EffectBeat(PenaltyEffect.BREAK, frame.penaltyHighlight() ? new Tone(CardCue.SNAP, 1, .87f)
                    : new Tone(CardCue.SNAP, .78f, 1));
        }
        if (!(event instanceof CardEffect.PenaltySent sent)) return null;
        // 转移与反弹保持原数字，即使原来已到 MAX 也不能再次扣响。
        if (sent.via() == CardKind.REVERSE) {
            return new EffectBeat(0, frame.penaltyHighlight() ? new Tone(CardCue.REBOUND, 1, .86f)
                    : new Tone(CardCue.REBOUND, .74f, 1));
        }
        if (sent.via() == CardKind.SKIP) {
            return new EffectBeat(PenaltyEffect.IMPACT, new Tone(CardCue.VAULT));
        }
        int amount = sent.amount();
        if (PenaltyEffect.previousAmount(sent) == 0) {
            return new EffectBeat(0, amount == 2 ? new Tone(CardCue.TENSION, .91f, 1.06f)
                    : new Tone(CardCue.TENSION, 1, .94f));
        }
        // 扣响已经包含撞击低频。+4、+6、+8、+10 逐档加重并降低音高。
        if (amount == PenaltyStyle.CAP) return new EffectBeat(PenaltyEffect.IMPACT, new Tone(CardCue.CLASP));
        int step = (amount - 4) / 2;
        return new EffectBeat(PenaltyEffect.IMPACT, new Tone(CardCue.THUD, .66f + .075f * step, 1.16f - .1f * step));
    }
}
