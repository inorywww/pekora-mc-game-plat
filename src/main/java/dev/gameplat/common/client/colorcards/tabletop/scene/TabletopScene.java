package dev.gameplat.common.client.colorcards.tabletop.scene;

import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight;
import dev.gameplat.common.client.colorcards.tabletop.layout.HandFan;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/** 每帧只分配公开牌的绘制位置。静态区域不包含正在移动的牌，不修改同步快照。 */
public record TabletopScene(PublicPiles piles, List<Hand> hands, List<CardFlight> flights,
                            Optional<Float> openingProgress, Optional<DrawNotice> drawNotice,
                            Optional<ComboNotice> comboNotice, Optional<ClearNotice> clearNotice,
                            Optional<ClearRibbon> clearRibbon, Optional<ReverseEffect> reverseEffect,
                            Optional<SkipEffect> skipEffect, Optional<BonusNotice> bonusNotice,
                            Optional<PenaltyEffect> penaltyEffect, Optional<ColorSpread> colorSpread,
                            Optional<ShieldEffect> shieldEffect, Optional<LightningState> lightning,
                            Optional<LightningCheck> lightningCheck, Optional<LightningStrike> lightningStrike,
                            Optional<AnnounceNotice> announceNotice, Optional<RoundEndEffect> roundEndEffect,
                            Optional<RecycleStack> recycleStack, Indicators indicators) {
    /** 随播放进度变化，不能从可能领先多个动作的最新快照取值。 */
    public record Indicators(boolean clockwise, int penaltySeat, int penalty, CardColor penaltyColor,
                             float penaltyOpacity) {
        static final Indicators INITIAL = new Indicators(true, -1, 0, CardColor.NONE, 1);

        static Indicators from(ColorCardsTabletop view, CardColor edge) {
            return view.turn().map(t -> new Indicators(t.clockwise(), t.penalty() > 0 ? t.seat() : -1,
                    t.penalty(), t.penalty() > 0 ? edge : CardColor.NONE, 1)).orElse(INITIAL);
        }

        Indicators reversed(boolean direction) {
            return new Indicators(direction, penaltySeat, penalty, penaltyColor, penaltyOpacity);
        }

        Indicators withoutPenalty() {
            return new Indicators(clockwise, -1, 0, CardColor.NONE, 1);
        }

        Indicators edge(CardColor color) {
            return new Indicators(clockwise, penaltySeat, penalty, color, penaltyOpacity);
        }

        Indicators dimmed(float strength) {
            return new Indicators(clockwise, penaltySeat, penalty, penaltyColor, 1 - .62f * strength);
        }
    }

    /** 传递和判定前半段一律退让。等结果真正揭晓才区分命中与未命中。 */
    public float penaltyOpacity() {
        if (lightningStrike.isPresent() && !lightningStrike.get().afterglow()) {
            var strike = lightningStrike.get();
            return strike.actualDraw() > 0 ? .38f : .38f + .62f * Math.max(0, strike.progress() * 4 - 3);
        }
        if (lightningCheck.isPresent()) {
            var check = lightningCheck.get();
            if (check.progress() <= LightningCheck.REVEAL || check.hit()) return .38f;
            return .38f + .62f * check.release();
        }
        if (lightning.isPresent()) {
            var state = lightning.get();
            if (state.phase() == LightningPhase.PASSING) return 1 - .62f * state.progress();
            if (state.hit()) return .38f;
        }
        return indicators.penaltyOpacity();
    }

    public enum ComboKind { SAME_NUMBER, STRAIGHT }

    public enum PenaltyPhase { SEND, PRESS, ACCEPT, RELEASE }

    public enum PenaltyMotion { LAUNCH, STACK, PRESS, REFLECT, PASS, SNAP }

    public enum LightningPhase { HELD, PASSING }

    public enum StrikeOutcome { SHIELD_BLOCKED, HAND_STRIKE }

    public record ComboNotice(ComboKind kind, int firstNumber, int lastNumber, int count,
                              CardColor finalColor, float alpha) {
        public ComboNotice withAlpha(float nextAlpha) {
            return new ComboNotice(kind, firstNumber, lastNumber, count, finalColor, nextAlpha);
        }
    }

    public record ClearNotice(CardColor color, int totalRemoved, float alpha) {
        public ClearNotice withAlpha(float nextAlpha) {
            return new ClearNotice(color, totalRemoved, nextAlpha);
        }
    }

    public record ClearRibbon(int chair, CardColor color, float progress, int extra) {}

    public record ReverseEffect(boolean clockwise, boolean defense, int sourceChair, int targetChair,
                                float progress, boolean returning) {
        public int arrivalChair() {
            return returning ? sourceChair : targetChair;
        }

        public boolean visualClockwise() {
            return progress < .5f ? !clockwise : clockwise;
        }
    }

    public record SkipEffect(int sourceChair, int targetChair, boolean bypass, int amount, float progress,
                             int nextChair, boolean clockwise) {
        /** 木章触桌、头像盖印和木声共用同一拍。 */
        public static final float STAMP = .4f;
    }

    public boolean visualClockwise() {
        return reverseEffect.map(ReverseEffect::visualClockwise).orElse(indicators.clockwise());
    }

    public int stampedSeat() {
        var skip = skipEffect.orElse(null);
        if (skip == null || skip.bypass() || skip.progress() < SkipEffect.STAMP) return -1;
        for (var hand : hands) if (hand.chairIndex() == skip.targetChair()) return hand.seat();
        return -1;
    }

    public record BonusNotice(int chair, float alpha) {
        public BonusNotice withAlpha(float nextAlpha) {
            return new BonusNotice(chair, nextAlpha);
        }
    }

    public record PenaltyEffect(PenaltyPhase phase, int sourceChair, int targetChair,
                                int previousAmount, int amount, int actualDraw,
                                boolean stacked, float progress, PenaltyMotion motion, CardColor color,
                                CardColor previousColor, boolean showpiece) {
        public static final float IMPACT = .30f;
        public static final float BREAK = .18f;

        public static int previousAmount(CardEffect.PenaltySent sent) {
            return sent.amount() - switch (sent.via()) {
                case DRAW_TWO -> 2;
                case WILD_DRAW_FOUR -> 4;
                default -> 0;
            };
        }

        public int shownAmount() {
            return stacked && progress < IMPACT ? previousAmount : amount;
        }

        public CardColor shownColor() {
            return stacked && progress < IMPACT ? previousColor : color;
        }

        public PenaltyStyle style() {
            return PenaltyStyle.of(amount);
        }
    }

    public record ColorSpread(CardColor color, float progress) {}

    public record ShieldEffect(int chair, CardEffect.ShieldUse use, float progress) {}

    public record LightningState(LightningPhase phase, int chair, int targetChair,
                                 boolean clockwise, int power, boolean hit, float progress, boolean summoned) {
        public LightningStyle style() {
            return LightningStyle.of(power);
        }
    }

    /** 画面不接收判定色。揭晓前威力和命中位也只能取蓄电前的值。 */
    public record LightningCheck(int chair, int powerAfter, boolean hit, float progress, int powerBefore) {
        public static final float REVEAL = .5f;

        public LightningCheck(int chair, int powerAfter, boolean hit, float progress) {
            this(chair, powerAfter, hit, progress, powerAfter);
        }

        /** 数字在揭晓时切换，环境和云体再向新威力靠拢。满级未中仍须从 8 开始。 */
        public float displayPower() {
            float t = Math.min(1, release());
            return powerBefore + (powerAfter - powerBefore) * t * t * (3 - 2 * t);
        }

        public float release() {
            return Math.max(0, (progress - REVEAL) / (1 - REVEAL));
        }
    }

    public record LightningStrike(int chair, StrikeOutcome outcome, int power, int actualDraw,
                                  float progress, boolean showpiece, long ageMillis, boolean afterglow) {
        public LightningStrike(int chair, StrikeOutcome outcome, int power, int actualDraw,
                               float progress, boolean showpiece) {
            this(chair, outcome, power, actualDraw, progress, showpiece, -1, false);
        }
    }

    public record AnnounceNotice(int chair, float alpha, long ageMillis) {}

    public record RoundEndEffect(OptionalInt winnerChair, float progress) {}

    public record RecycleStack(int count, float progress) {}

    public record DrawNotice(int chair, int count) {}

    TabletopScene(PublicPiles piles, List<Hand> hands, List<CardFlight> flights) {
        this(piles, hands, flights, Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Indicators.INITIAL);
    }

    public TabletopScene(PublicPiles piles, List<Hand> hands, List<CardFlight> flights,
                         Optional<Float> openingProgress, Optional<DrawNotice> drawNotice) {
        this(piles, hands, flights, openingProgress, drawNotice, Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Indicators.INITIAL);
    }

    public List<HandFan.Placement> stationary(Hand hand, UUID viewer) {
        // 固定飞行端点的扇面间距，给正在飞行的牌留出槽位，含已达 12 张上限的扇面。
        for (var flight : flights) {
            if (flight.hand().seat() == hand.seat()) {
                var fan = HandFan.forViewer(flight.hand(), viewer);
                if (flight.kind() == CardFlight.FlightKind.DRAW && flight.hand().count() > fan.size() && !fan.isEmpty()) {
                    // 满扇面时只让出正在飞入的槽位，尚未发出的牌不提前挤掉原有牌背。
                    return HandFan.excluding(fan, hand.count(), flight.slot(), flights.size());
                }
                int reserved = flight.hand().count() - hand.count();
                return fan.subList(0, Math.max(0, fan.size() - reserved));
            }
        }
        return HandFan.forViewer(hand, viewer);
    }

    static Optional<AnnounceNotice> filterSingleCardAnnounce(
            Optional<AnnounceNotice> announce, List<Hand> hands) {
        if (announce.isEmpty()) return Optional.empty();
        int chair = announce.get().chair();
        for (var hand : hands) {
            if (hand.chairIndex() == chair) {
                return hand.count() == 1 ? announce : Optional.empty();
            }
        }
        return Optional.empty();
    }

}
