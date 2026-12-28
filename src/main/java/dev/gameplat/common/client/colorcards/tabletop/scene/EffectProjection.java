package dev.gameplat.common.client.colorcards.tabletop.scene;

import dev.gameplat.common.client.colorcards.tabletop.animation.CardMotion;
import dev.gameplat.common.client.colorcards.tabletop.animation.DrawAnimation;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.*;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;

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
    private CardColor faceColor = CardColor.NONE;
    private boolean boltHit;
    private boolean summoning;

    EffectProjection(ColorCardsTabletop before, IntUnaryOperator chairOf) {
        this.chairOf = chairOf;
        indicators = Indicators.from(before, before.piles().faceColor());
        faceColor = before.piles().faceColor();
        before.turn().ifPresent(turn -> turn.bolt().ifPresent(bolt -> {
            boltSeat = turn.seat();
            boltPower = bolt.power();
            boltHit = bolt.hit();
        }));
    }

    void complete(Event event) {
        if (event instanceof Played played && played.kind() == CardKind.LIGHTNING) {
            summoning = true;
        } else if (event instanceof Played played && played.color() != CardColor.NONE) {
            faceColor = played.color();
        } else if (event instanceof CardEffect.ColorChosen chosen) {
            faceColor = chosen.color();
        } else if (event instanceof CardEffect.Reversed rev) {
            indicators = indicators.reversed(rev.clockwise());
        } else if (event instanceof CardEffect.PenaltySent sent) {
            indicators = new Indicators(indicators.clockwise(), sent.target(), sent.amount(), faceColor, 1);
        } else if (event instanceof CardEffect.PenaltyAccepted
                || (event instanceof CardEffect.Shielded shield && shield.use() == CardEffect.ShieldUse.ORDINARY)) {
            indicators = indicators.withoutPenalty();
        } else if (event instanceof CardEffect.Shielded shielded
                && shielded.use() == CardEffect.ShieldUse.LIGHTNING) {
            boltSeat = -1;
            boltPower = 0;
            boltHit = false;
        } else if (event instanceof LightningEffect.Passed passed) {
            summoning = false;
            boltSeat = passed.target();
            boltPower = passed.power();
            boltHit = false;
        } else if (event instanceof LightningEffect.Checked checked) {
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

    /** 防御牌触桌即获胜。只把旧捆绑带解开，不伪造接受、转移、罚摸或第二次强冲击。 */
    void winningTouch(float progress) {
        float sinceTouch = (progress - CardMotion.TOUCH) * TurnPacing.PLAY;
        if (sinceTouch >= -30) releasePenalty(sinceTouch);
    }

    private void releasePenalty(float millis) {
        if (indicators.penalty() <= 0 || millis >= 180) return;
        int chair = chairOf.applyAsInt(indicators.penaltySeat());
        if (chair < 0) return;
        float t = PenaltyEffect.BREAK + millis * (millis < 0 ? PenaltyEffect.BREAK / 30 : (1 - PenaltyEffect.BREAK) / 180);
        penaltyEffect = Optional.of(new PenaltyEffect(PenaltyPhase.RELEASE, chair, chair, indicators.penalty(),
                indicators.penalty(), 0, false, t, PenaltyMotion.SNAP, indicators.penaltyColor(), indicators.penaltyColor(), false));
        if (millis >= 0) indicators = indicators.withoutPenalty();
    }

    void resolveHeldBolt() {
        if (lightning.isEmpty() && lightningStrike.isEmpty() && boltSeat >= 0 && boltPower >= LightningStyle.MIN_POWER) {
            int chair = chairOf.applyAsInt(boltSeat);
            if (chair >= 0) {
                lightning = Optional.of(new LightningState(LightningPhase.HELD, chair, -1,
                        indicators.clockwise(), boltPower, boltHit, 0f, false));
            }
        }
    }

    private static int nextChair(ColorCardsTabletop before, int target, boolean clockwise) {
        int start = ColorCards.CHAIRS.rank(target);
        for (int step = 1; step < ColorCards.CHAIRS.size(); step++) {
            int rank = Math.floorMod(start + (clockwise ? step : -step), ColorCards.CHAIRS.size());
            int chair = ColorCards.CHAIRS.at(rank);
            for (var hand : before.hands()) if (hand.chairIndex() == chair) return chair;
        }
        return -1;
    }

    boolean strike(LightningEffect.Accepted accepted, PlaybackFrame frame, int actualDraw) {
        int chair = chairOf.applyAsInt(accepted.seat());
        if (chair < 0) return false;
        var timing = frame.strike().orElse(null);
        lightningStrike = Optional.of(new LightningStrike(chair, StrikeOutcome.HAND_STRIKE,
                accepted.power(), actualDraw, timing == null ? frame.progress() : timing.progress(),
                frame.lightningHighlight(accepted), timing == null ? frame.wallElapsedMillis() : timing.ageMillis(),
                timing != null && timing.event() < frame.eventIndex()));
        return true;
    }

    boolean apply(Event active, PlaybackFrame frame, int available) {
        var batch = frame.batch();
        if (active instanceof CardEffect.Reversed rev) {
            int src = chairOf.applyAsInt(rev.source());
            int dst = chairOf.applyAsInt(rev.target());
            if (src < 0 || dst < 0) return false;
            indicators = indicators.reversed(rev.clockwise());
            var events = batch.actions().get(frame.actionIndex()).events();
            int next = frame.eventIndex() + 1;
            boolean returning = !rev.defense() && next < events.size()
                    && events.get(next) instanceof CardEffect.BonusGranted bonus && bonus.seat() == rev.source();
            reverseEffect = Optional.of(new ReverseEffect(rev.clockwise(), rev.defense(), src, dst,
                    frame.progress(), returning));
            if (rev.defense() && indicators.penalty() > 0) {
                penaltyEffect = Optional.of(new PenaltyEffect(PenaltyPhase.PRESS, src, dst, indicators.penalty(),
                        indicators.penalty(), 0, false, frame.progress(), PenaltyMotion.PRESS,
                        indicators.penaltyColor(), indicators.penaltyColor(), frame.penaltyHighlight()));
            }
        } else if (active instanceof CardEffect.Skipped skip) {
            int src = chairOf.applyAsInt(skip.source());
            int dst = chairOf.applyAsInt(skip.target());
            if (src < 0 || dst < 0) return false;
            // 最新快照可能已走过多个回合，按这一拍的方向找被跳过者之后的首个实际椅位。
            int next = nextChair(batch.before(), dst, indicators.clockwise());
            if (next < 0) return false;
            skipEffect = Optional.of(new SkipEffect(src, dst, false, 0, frame.progress(), next, indicators.clockwise()));
        } else if (active instanceof CardEffect.PenaltySent sent) {
            int src = chairOf.applyAsInt(sent.source());
            int dst = chairOf.applyAsInt(sent.target());
            if (src < 0 || dst < 0) return false;
            int prev = PenaltyEffect.previousAmount(sent);
            var motion = switch (sent.via()) {
                case SKIP -> PenaltyMotion.PASS;
                case REVERSE -> PenaltyMotion.REFLECT;
                default -> prev == 0 ? PenaltyMotion.LAUNCH : PenaltyMotion.STACK;
            };
            penaltyEffect = Optional.of(new PenaltyEffect(PenaltyPhase.SEND, src, dst, prev, sent.amount(), 0,
                    motion == PenaltyMotion.STACK, frame.progress(), motion, faceColor,
                    indicators.penaltyColor(), frame.penaltyHighlight()));
            if (sent.via() == CardKind.SKIP) {
                skipEffect = Optional.of(new SkipEffect(src, dst, true, sent.amount(),
                        frame.progress(), dst, indicators.clockwise()));
            } else if (sent.via() == CardKind.REVERSE) {
                reverseEffect = Optional.of(new ReverseEffect(indicators.clockwise(), true, src, dst, 1.0f, false));
            }
        } else if (active instanceof CardEffect.PenaltyAccepted accepted) {
            int src = chairOf.applyAsInt(accepted.seat());
            if (src < 0) return false;
            int actualDraw = DrawAnimation.penaltyCount(batch.actions().get(frame.actionIndex()).events(),
                    frame.eventIndex(), available);
            penaltyEffect = Optional.of(new PenaltyEffect(PenaltyPhase.ACCEPT, src, src, accepted.amount(),
                    accepted.amount(), actualDraw, false, frame.progress(), PenaltyMotion.SNAP,
                    indicators.penaltyColor(), indicators.penaltyColor(), frame.penaltyHighlight()));
        } else if (active instanceof CardEffect.ColorChosen chosen) {
            colorSpread = Optional.of(new ColorSpread(chosen.color(), frame.progress()));
        } else if (active instanceof CardEffect.Shielded shielded) {
            int chair = chairOf.applyAsInt(shielded.seat());
            if (chair < 0) return false;
            shieldEffect = Optional.of(new ShieldEffect(chair, shielded.use(), frame.progress()));
            if (shielded.use() == CardEffect.ShieldUse.LIGHTNING) {
                int strikePower = Math.max(LightningStyle.MIN_POWER, boltPower);
                lightningStrike = Optional.of(new LightningStrike(
                        chair, StrikeOutcome.SHIELD_BLOCKED, strikePower, 0, frame.progress(), false));
            }
        } else if (active instanceof LightningEffect.Passed passed) {
            int src = chairOf.applyAsInt(passed.source());
            int dst = chairOf.applyAsInt(passed.target());
            if (src < 0 || dst < 0) return false;
            lightning = Optional.of(new LightningState(LightningPhase.PASSING, src, dst,
                    passed.clockwise(), passed.power(), false, frame.progress(), summoning));
        } else if (active instanceof LightningEffect.Checked checked) {
            int chair = chairOf.applyAsInt(checked.seat());
            if (chair < 0) return false;
            // 未命中时在判定后半段立即展示增强后的威力，随后等待本席操作结束再传递。
            boolean revealed = frame.progress() >= LightningCheck.REVEAL;
            int previous = Math.max(LightningStyle.MIN_POWER, boltPower);
            int displayPower = revealed ? checked.powerAfter() : previous;
            boolean displayHit = revealed && checked.hit();
            lightning = Optional.of(new LightningState(LightningPhase.HELD, chair, -1,
                    indicators.clockwise(), displayPower, displayHit, 0f, false));
            lightningCheck = Optional.of(new LightningCheck(chair, displayPower, displayHit, frame.progress(), previous));
        } else if (active instanceof LightningEffect.Accepted accepted) {
            int actualDraw = DrawAnimation.penaltyCount(batch.actions().get(frame.actionIndex()).events(),
                    frame.eventIndex(), available);
            if (!strike(accepted, frame, actualDraw)) return false;
            boltSeat = -1;
            boltPower = 0;
            boltHit = false;
        } else if (active instanceof RoundEnded ended) {
            if (ended.winner().isPresent()) {
                releasePenalty(frame.elapsedMillis() + TurnPacing.PLAY * (1 - CardMotion.TOUCH));
            }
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
