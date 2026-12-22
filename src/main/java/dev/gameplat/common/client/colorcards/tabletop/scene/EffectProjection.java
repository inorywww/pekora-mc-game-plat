package dev.gameplat.common.client.colorcards.tabletop.scene;

import dev.gameplat.common.client.colorcards.tabletop.animation.DrawAnimation;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.*;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.IntUnaryOperator;

/** 当前采样帧的方向、惩罚与特效。先重放已完成事件，再计算正在播放的效果。 */
final class EffectProjection {
    private final IntUnaryOperator chairOf;
    Optional<ReverseEffect> reverseEffect = Optional.empty();
    Optional<SkipEffect> skipEffect = Optional.empty();
    Optional<PenaltyEffect> penaltyEffect = Optional.empty();
    Optional<ColorSpread> colorSpread = Optional.empty();
    Optional<ShieldEffect> shieldEffect = Optional.empty();
    Optional<LightningState> lightning = Optional.empty();
    Optional<LightningCheck> lightningCheck = Optional.empty();
    Optional<LightningStrike> lightningStrike = Optional.empty();
    Optional<RoundEndEffect> roundEndEffect = Optional.empty();
    Indicators indicators;
    private int boltSeat = -1;
    private int boltPower;
    private CardColor targetColor = CardColor.NONE;
    private boolean boltHit;

    EffectProjection(ColorCardsTabletop before, IntUnaryOperator chairOf) {
        this.chairOf = chairOf;
        indicators = Indicators.from(before);
        targetColor = before.piles().faceColor();
        before.turn().ifPresent(turn -> turn.bolt().ifPresent(bolt -> {
            targetColor = bolt.targetColor();
            boltSeat = turn.seat();
            boltPower = bolt.power();
            boltHit = bolt.hit();
        }));
    }

    void complete(Event event) {
        if (event instanceof Played played && played.color() != CardColor.NONE) {
            targetColor = played.color();
        } else if (event instanceof CardEffect.ColorChosen chosen) {
            targetColor = chosen.color();
        } else if (event instanceof CardEffect.Reversed rev) {
            indicators = indicators.reversed(rev.clockwise());
        } else if (event instanceof CardEffect.PenaltySent sent) {
            indicators = new Indicators(indicators.clockwise(), sent.target(), sent.amount());
        } else if (event instanceof CardEffect.PenaltyAccepted
                || (event instanceof CardEffect.Shielded shield && shield.use() == CardEffect.ShieldUse.ORDINARY)) {
            indicators = indicators.withoutPenalty();
        } else if (event instanceof CardEffect.Shielded shielded
                && shielded.use() == CardEffect.ShieldUse.LIGHTNING) {
            boltSeat = -1;
            boltPower = 0;
            boltHit = false;
        } else if (event instanceof LightningEffect.Passed passed) {
            boltSeat = passed.target();
            boltPower = passed.power();
            boltHit = false;
        } else if (event instanceof LightningEffect.Checked checked) {
            targetColor = checked.targetColor();
            boltSeat = checked.seat();
            boltPower = checked.powerAfter();
            boltHit = checked.hit();
        } else if (event instanceof LightningEffect.Accepted || event instanceof RoundEnded) {
            if (event instanceof RoundEnded) indicators = indicators.withoutPenalty();
            boltSeat = -1;
            boltPower = 0;
            boltHit = false;
        }
    }

    void resolveHeldBolt() {
        if (lightning.isEmpty() && lightningStrike.isEmpty() && boltSeat >= 0 && boltPower >= LightningStyle.MIN_POWER) {
            int chair = chairOf.applyAsInt(boltSeat);
            if (chair >= 0) {
                lightning = Optional.of(new LightningState(LightningPhase.HELD, chair, -1,
                        indicators.clockwise(), boltPower, boltHit, 0f, targetColor));
            }
        }
    }

    boolean apply(Event active, PlaybackFrame frame, int available) {
        var batch = frame.batch();
        if (active instanceof CardEffect.Reversed rev) {
            int src = chairOf.applyAsInt(rev.source());
            int dst = chairOf.applyAsInt(rev.target());
            if (src < 0 || dst < 0) return false;
            indicators = indicators.reversed(rev.clockwise());
            reverseEffect = Optional.of(new ReverseEffect(rev.clockwise(), rev.defense(), src, dst, frame.progress()));
        } else if (active instanceof CardEffect.Skipped skip) {
            int src = chairOf.applyAsInt(skip.source());
            int dst = chairOf.applyAsInt(skip.target());
            if (src < 0 || dst < 0) return false;
            skipEffect = Optional.of(new SkipEffect(src, dst, false, 0, frame.progress()));
        } else if (active instanceof CardEffect.PenaltySent sent) {
            int src = chairOf.applyAsInt(sent.source());
            int dst = chairOf.applyAsInt(sent.target());
            if (src < 0 || dst < 0) return false;
            int added = sent.via() == CardKind.DRAW_TWO ? 2
                    : sent.via() == CardKind.WILD_DRAW_FOUR ? 4 : 0;
            int prev = Math.max(0, sent.amount() - added);
            boolean stacked = added > 0 && prev > 0;
            penaltyEffect = Optional.of(new PenaltyEffect(PenaltyPhase.SEND, src, dst, prev,
                    sent.amount(), 0, stacked, frame.progress()));
            if (sent.via() == CardKind.SKIP) {
                skipEffect = Optional.of(new SkipEffect(src, dst, true, sent.amount(), frame.progress()));
            } else if (sent.via() == CardKind.REVERSE) {
                reverseEffect = Optional.of(new ReverseEffect(indicators.clockwise(), true, src, dst, 1.0f));
            }
        } else if (active instanceof CardEffect.PenaltyAccepted accepted) {
            int src = chairOf.applyAsInt(accepted.seat());
            if (src < 0) return false;
            int actualDraw = DrawAnimation.penaltyCount(batch.actions().get(frame.actionIndex()).events(),
                    frame.eventIndex(), available);
            penaltyEffect = Optional.of(new PenaltyEffect(PenaltyPhase.ACCEPT, src, -1, accepted.amount(),
                    accepted.amount(), actualDraw, false, frame.progress()));
        } else if (active instanceof CardEffect.ColorChosen chosen) {
            colorSpread = Optional.of(new ColorSpread(chosen.color(), frame.progress()));
        } else if (active instanceof CardEffect.Shielded shielded) {
            int chair = chairOf.applyAsInt(shielded.seat());
            if (chair < 0) return false;
            shieldEffect = Optional.of(new ShieldEffect(chair, shielded.use(), frame.progress()));
            if (shielded.use() == CardEffect.ShieldUse.LIGHTNING) {
                int strikePower = Math.max(LightningStyle.MIN_POWER, boltPower);
                lightningStrike = Optional.of(new LightningStrike(
                        chair, StrikeOutcome.SHIELD_BLOCKED, strikePower, 0, frame.progress(), targetColor));
            }
        } else if (active instanceof LightningEffect.Passed passed) {
            int src = chairOf.applyAsInt(passed.source());
            int dst = chairOf.applyAsInt(passed.target());
            if (src < 0 || dst < 0) return false;
            // 主动护盾后的顶牌可能无色。只取同一动作中下一次判定的目标，不提前读取结果。
            if (targetColor == CardColor.NONE) {
                var events = batch.actions().get(frame.actionIndex()).events();
                for (int i = frame.eventIndex() + 1; i < events.size(); i++) {
                    if (events.get(i) instanceof LightningEffect.Checked next) {
                        if (next.seat() == passed.target()) targetColor = next.targetColor();
                        break;
                    }
                }
            }
            lightning = Optional.of(new LightningState(LightningPhase.PASSING, src, dst,
                    passed.clockwise(), passed.power(), false, frame.progress(), targetColor));
        } else if (active instanceof LightningEffect.Checked checked) {
            int chair = chairOf.applyAsInt(checked.seat());
            if (chair < 0) return false;
            // 未命中时在判定后半段立即展示增强后的威力，随后等待本席操作结束再传递。
            int displayPower = (frame.progress() >= 0.5f || boltPower == 0) ? checked.powerAfter() : boltPower;
            boolean displayHit = checked.hit() && frame.progress() >= 0.5f;
            lightning = Optional.of(new LightningState(LightningPhase.HELD, chair, -1,
                    indicators.clockwise(), displayPower, displayHit, 0f, checked.targetColor()));
            lightningCheck = Optional.of(new LightningCheck(chair, checked.targetColor(),
                    checked.rolledColor(), checked.powerAfter(), checked.hit(), frame.progress()));
        } else if (active instanceof LightningEffect.Accepted accepted) {
            int chair = chairOf.applyAsInt(accepted.seat());
            if (chair < 0) return false;
            int actualDraw = DrawAnimation.penaltyCount(batch.actions().get(frame.actionIndex()).events(),
                    frame.eventIndex(), available);
            lightningStrike = Optional.of(new LightningStrike(
                    chair, StrikeOutcome.HAND_STRIKE, accepted.power(), actualDraw, frame.progress(), targetColor));
            boltSeat = -1;
            boltPower = 0;
            boltHit = false;
        } else if (active instanceof RoundEnded ended) {
            indicators = indicators.withoutPenalty();
            boltSeat = -1;
            boltPower = 0;
            boltHit = false;
            OptionalInt winnerChair = OptionalInt.empty();
            if (ended.winner().isPresent()) {
                int chair = chairOf.applyAsInt(ended.winner().getAsInt());
                if (chair < 0) return false;
                winnerChair = OptionalInt.of(chair);
            }
            roundEndEffect = Optional.of(new RoundEndEffect(winnerChair, frame.progress()));
        }
        return true;
    }
}
