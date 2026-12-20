package dev.gameplat.common.client.colorcards.tabletop;

import dev.gameplat.common.game.colorcards.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.CardEffect;
import dev.gameplat.engine.games.colorcards.LightningEffect;
import dev.gameplat.engine.games.colorcards.PublicAction.*;
import dev.gameplat.engine.games.colorcards.PublicPiles;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/** 每帧只分配公开牌的绘制位置。静态区域不包含正在移动的牌，不修改同步快照。 */
public record TabletopScene(PublicPiles piles, List<Hand> hands, List<Flight> flights,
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
    public record Indicators(boolean clockwise, int penaltySeat, int penalty) {
        static final Indicators INITIAL = new Indicators(true, -1, 0);

        static Indicators from(ColorCardsTabletop view) {
            return view.turn().map(t -> new Indicators(t.clockwise(), t.penalty() > 0 ? t.seat() : -1,
                    t.penalty())).orElse(INITIAL);
        }

        Indicators reversed(boolean direction) {
            return new Indicators(direction, penaltySeat, penalty);
        }

        Indicators withoutPenalty() {
            return new Indicators(clockwise, -1, 0);
        }
    }

    public enum ComboKind { SAME_NUMBER, STRAIGHT }

    public enum FlightKind { DRAW, PLAY, CLEAR_BACK }

    public enum PenaltyPhase { SEND, ACCEPT }

    public enum LightningPhase { HELD, PASSING }

    public enum StrikeOutcome { SHIELD_BLOCKED, HAND_STRIKE }

    public record ComboNotice(ComboKind kind, int firstNumber, int lastNumber, int count,
                              CardColor finalColor, float alpha) {
        ComboNotice withAlpha(float nextAlpha) {
            return new ComboNotice(kind, firstNumber, lastNumber, count, finalColor, nextAlpha);
        }
    }

    public record ClearNotice(CardColor color, int totalRemoved, float alpha) {
        ClearNotice withAlpha(float nextAlpha) {
            return new ClearNotice(color, totalRemoved, nextAlpha);
        }
    }

    public record ClearRibbon(int chair, CardColor color, float progress) {}

    public record ReverseEffect(boolean clockwise, boolean defense, int sourceChair, int targetChair, float progress) {}

    public record SkipEffect(int sourceChair, int targetChair, boolean bypass, int amount, float progress) {}

    public record BonusNotice(int chair, float alpha) {
        BonusNotice withAlpha(float nextAlpha) {
            return new BonusNotice(chair, nextAlpha);
        }
    }

    public record PenaltyEffect(PenaltyPhase phase, int sourceChair, int targetChair,
                                int previousAmount, int amount, int actualDraw,
                                boolean stacked, float progress) {
        public PenaltyStyle style() {
            return PenaltyStyle.of(amount);
        }
    }

    public record ColorSpread(CardColor color, float progress) {}

    public record ShieldEffect(int chair, CardEffect.ShieldUse use, float progress) {}

    public record LightningState(LightningPhase phase, int chair, int targetChair,
                                 boolean clockwise, int power, boolean hit, float progress) {
        public LightningStyle style() {
            return LightningStyle.of(power);
        }
    }

    public record LightningCheck(int chair, CardColor targetColor, CardColor rolledColor,
                                 int powerAfter, boolean hit, float progress) {}

    public record LightningStrike(int chair, StrikeOutcome outcome, int power, int actualDraw, float progress) {}

    public record AnnounceNotice(int chair, float alpha) {
        AnnounceNotice withAlpha(float nextAlpha) {
            return new AnnounceNotice(chair, nextAlpha);
        }
    }

    public record RoundEndEffect(OptionalInt winnerChair, float progress) {}

    public record RecycleStack(int count, float progress) {}

    record DrawNotice(int chair, int count) {}

    TabletopScene(PublicPiles piles, List<Hand> hands, List<Flight> flights) {
        this(piles, hands, flights, Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Indicators.INITIAL);
    }

    TabletopScene(PublicPiles piles, List<Hand> hands, List<Flight> flights,
                  Optional<Float> openingProgress, Optional<DrawNotice> drawNotice) {
        this(piles, hands, flights, openingProgress, drawNotice, Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Indicators.INITIAL);
    }

    record Flight(Hand hand, int slot, int pileSize, Optional<Played> face, FlightKind kind, float progress) {
        static Flight draw(Hand hand, int slot, int pileSize, float progress) {
            return new Flight(hand, slot, pileSize, Optional.empty(), FlightKind.DRAW, progress);
        }

        static Flight play(Hand hand, int slot, int pileSize, Played face, float progress) {
            return new Flight(hand, slot, pileSize, Optional.of(face), FlightKind.PLAY, progress);
        }

        static Flight clearBack(Hand hand, int slot, int pileSize, float progress) {
            return new Flight(hand, slot, pileSize, Optional.empty(), FlightKind.CLEAR_BACK, progress);
        }

        CardMotion motion(TabletopLayout layout) {
            return switch (kind) {
                case DRAW -> CardMotion.draw(layout, pileSize, hand, slot);
                case PLAY -> CardMotion.play(layout, hand, slot, pileSize);
                case CLEAR_BACK -> CardMotion.clearBack(layout, hand, slot, pileSize);
            };
        }
    }

    List<HandFan.Placement> stationary(Hand hand, UUID viewer) {
        // 固定飞行端点的扇面间距，给正在飞行的牌留出槽位，含已达 12 张上限的扇面。
        for (var flight : flights) {
            if (flight.hand().seat() == hand.seat()) {
                var fan = HandFan.forViewer(flight.hand(), viewer);
                if (flight.kind() == FlightKind.DRAW && flight.hand().count() > fan.size() && !fan.isEmpty()) {
                    // 满扇面时只让出正在飞入的槽位，尚未发出的牌不提前挤掉原有牌背。
                    return HandFan.excluding(fan, hand.count(), flight.slot(), flights.size());
                }
                int reserved = flight.hand().count() - hand.count();
                return fan.subList(0, Math.max(0, fan.size() - reserved));
            }
        }
        return HandFan.forViewer(hand, viewer);
    }

    static TabletopScene sample(ColorCardsTabletop latest, Optional<TabletopPlayback.Frame> playback) {
        return sample(latest, playback, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    }

    static TabletopScene sample(ColorCardsTabletop latest, Optional<TabletopPlayback.Frame> playback,
                                Optional<ComboNotice> comboNotice, Optional<ClearNotice> clearNotice,
                                Optional<BonusNotice> bonusNotice, Optional<AnnounceNotice> announceNotice) {
        boolean paused = latest.phase() == ColorCardsTabletop.Phase.PAUSED;
        Optional<ComboNotice> activeCombo = paused ? Optional.empty() : comboNotice;
        Optional<ClearNotice> activeClear = paused ? Optional.empty() : clearNotice;
        Optional<BonusNotice> activeBonus = paused ? Optional.empty() : bonusNotice;
        Optional<AnnounceNotice> activeAnnounce = paused || latest.phase() == ColorCardsTabletop.Phase.SETTLED
                ? Optional.empty() : filterSingleCardAnnounce(announceNotice, latest.hands());
        if (playback.isPresent() && !paused) {
            var frame = playback.get();
            var before = frame.batch().before();
            if (before.tableId().equals(latest.tableId()) && before.roundId().equals(latest.roundId())) {
                var state = new Projection(before, latest);
                if (state.advance(frame)) {
                    return state.scene(activeCombo, activeClear, activeBonus, activeAnnounce);
                }
            }
        }
        return new TabletopScene(latest.piles(), latest.hands(), List.of(),
                Optional.empty(), Optional.empty(), activeCombo, activeClear,
                Optional.empty(), Optional.empty(), Optional.empty(), activeBonus,
                Optional.empty(), Optional.empty(), Optional.empty(), steadyLightning(latest),
                Optional.empty(), Optional.empty(), activeAnnounce, Optional.empty(), Optional.empty(), Indicators.from(latest));
    }

    private static Optional<AnnounceNotice> filterSingleCardAnnounce(Optional<AnnounceNotice> announce,
                                                                     List<Hand> hands) {
        if (announce.isEmpty()) return Optional.empty();
        int chair = announce.get().chair();
        for (var hand : hands) {
            if (hand.chairIndex() == chair) {
                return hand.count() == 1 ? announce : Optional.empty();
            }
        }
        return Optional.empty();
    }

    private static Optional<LightningState> steadyLightning(ColorCardsTabletop latest) {
        if (latest.phase() == ColorCardsTabletop.Phase.SETTLED || latest.turn().isEmpty()) {
            return Optional.empty();
        }
        var turn = latest.turn().get();
        if (turn.bolt().isEmpty()) return Optional.empty();
        int chair = -1;
        for (var hand : latest.hands()) {
            if (hand.seat() == turn.seat()) {
                chair = hand.chairIndex();
                break;
            }
        }
        if (chair < 0) return Optional.empty();
        var bolt = turn.bolt().get();
        return Optional.of(new LightningState(LightningPhase.HELD, chair, -1,
                turn.clockwise(), bolt.power(), bolt.hit(), 0f));
    }

    /** 从包前快照直接定位到当前事件。跳帧、同帧重复渲染均不依赖前一次调用。 */
    private static final class Projection {
        private final List<Hand> hands = new ArrayList<>(4);
        private final List<Flight> flights = new ArrayList<>();
        private Optional<DrawNotice> notice = Optional.empty();
        private Optional<ClearRibbon> clearRibbon = Optional.empty();
        private Optional<ReverseEffect> reverseEffect = Optional.empty();
        private Optional<SkipEffect> skipEffect = Optional.empty();
        private Optional<PenaltyEffect> penaltyEffect = Optional.empty();
        private Optional<ColorSpread> colorSpread = Optional.empty();
        private Optional<ShieldEffect> shieldEffect = Optional.empty();
        private Optional<LightningState> lightning = Optional.empty();
        private Optional<LightningCheck> lightningCheck = Optional.empty();
        private Optional<LightningStrike> lightningStrike = Optional.empty();
        private Optional<RoundEndEffect> roundEndEffect = Optional.empty();
        private Optional<RecycleStack> recycleStack = Optional.empty();
        private Indicators indicators;
        private int boltSeat = -1;
        private int boltPower;
        private boolean boltHit;
        private int penaltyTotal;
        private int penaltyRemaining;
        private PublicPiles top;
        private int stock;
        private int discard;

        Projection(ColorCardsTabletop before, ColorCardsTabletop latest) {
            top = before.piles();
            stock = top.stockSize();
            discard = top.discardSize();
            indicators = Indicators.from(before);
            before.turn().ifPresent(turn -> turn.bolt().ifPresent(bolt -> {
                boltSeat = turn.seat();
                boltPower = bolt.power();
                boltHit = bolt.hit();
            }));
            // 数量随动画变化，但接替后应立即按最新操作者隐藏本人一排。
            for (var hand : latest.hands()) {
                for (var old : before.hands()) {
                    if (old.seat() == hand.seat()) hands.add(withCount(hand, old.count()));
                }
            }
        }

        boolean advance(TabletopPlayback.Frame frame) {
            var batch = frame.batch();
            if (hands.size() != batch.after().hands().size()) return false;
            for (int i = 0; i <= frame.actionIndex(); i++) {
                penaltyRemaining = 0;
                var events = batch.actions().get(i).events();
                int end = i == frame.actionIndex() ? frame.eventIndex() : events.size();
                for (int j = 0; j < end; j++) {
                    var event = events.get(j);
                    if (event instanceof CardEffect.PenaltyAccepted || event instanceof LightningEffect.Accepted) {
                        penaltyTotal = DrawAnimation.penaltyCount(events, j, stock + discard - 1);
                        penaltyRemaining = penaltyTotal;
                    }
                    if (!complete(events, j)) return false;
                }
            }
            var active = frame.events().get(0);
            boolean ok;
            if (active instanceof Played play) {
                if (frame.events().size() == 2 && frame.events().get(1) instanceof Cleared cleared) {
                    ok = clear(play, cleared, frame);
                } else {
                    ok = play(play, frame);
                }
            } else {
                // 最后一组出牌落地后，顶牌以服务端为准。挡雷护盾不盖顶，场上闪电不进弃牌堆。
                // 罚摸结束后失效的闪电才会归堆，不能用后续回收量反推本次雷击可摸牌数。
                if (!(active instanceof LightningEffect.Accepted) && !alignTop(frame)) return false;
                if (active instanceof Drew draw) {
                    ok = draw(draw, frame);
                } else {
                    ok = applyEffect(active, frame);
                }
            }
            if (!ok) return false;
            if (lightning.isEmpty() && boltSeat >= 0 && boltPower >= LightningStyle.MIN_POWER) {
                int chair = chairOf(boltSeat);
                if (chair >= 0) {
                    lightning = Optional.of(new LightningState(LightningPhase.HELD, chair, -1,
                            indicators.clockwise(), boltPower, boltHit, 0f));
                }
            }
            return true;
        }

        private boolean applyEffect(Event active, TabletopPlayback.Frame frame) {
            var batch = frame.batch();
            if (active instanceof CardEffect.Reversed rev) {
                int src = chairOf(rev.source());
                int dst = chairOf(rev.target());
                if (src < 0 || dst < 0) return false;
                indicators = indicators.reversed(rev.clockwise());
                reverseEffect = Optional.of(new ReverseEffect(rev.clockwise(), rev.defense(), src, dst, frame.progress()));
            } else if (active instanceof CardEffect.Skipped skip) {
                int src = chairOf(skip.source());
                int dst = chairOf(skip.target());
                if (src < 0 || dst < 0) return false;
                skipEffect = Optional.of(new SkipEffect(src, dst, false, 0, frame.progress()));
            } else if (active instanceof CardEffect.PenaltySent sent) {
                int src = chairOf(sent.source());
                int dst = chairOf(sent.target());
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
                int src = chairOf(accepted.seat());
                if (src < 0) return false;
                int actualDraw = DrawAnimation.penaltyCount(batch.actions().get(frame.actionIndex()).events(),
                        frame.eventIndex(), stock + discard - 1);
                penaltyEffect = Optional.of(new PenaltyEffect(PenaltyPhase.ACCEPT, src, -1, accepted.amount(),
                        accepted.amount(), actualDraw, false, frame.progress()));
            } else if (active instanceof CardEffect.ColorChosen chosen) {
                colorSpread = Optional.of(new ColorSpread(chosen.color(), frame.progress()));
            } else if (active instanceof CardEffect.Shielded shielded) {
                int chair = chairOf(shielded.seat());
                if (chair < 0) return false;
                shieldEffect = Optional.of(new ShieldEffect(chair, shielded.use(), frame.progress()));
                if (shielded.use() == CardEffect.ShieldUse.LIGHTNING) {
                    int strikePower = Math.max(LightningStyle.MIN_POWER, boltPower);
                    lightningStrike = Optional.of(new LightningStrike(
                            chair, StrikeOutcome.SHIELD_BLOCKED, strikePower, 0, frame.progress()));
                }
            } else if (active instanceof LightningEffect.Passed passed) {
                int src = chairOf(passed.source());
                int dst = chairOf(passed.target());
                if (src < 0 || dst < 0) return false;
                lightning = Optional.of(new LightningState(LightningPhase.PASSING, src, dst,
                        passed.clockwise(), passed.power(), false, frame.progress()));
            } else if (active instanceof LightningEffect.Checked checked) {
                int chair = chairOf(checked.seat());
                if (chair < 0) return false;
                // 未命中时在判定后半段立即展示增强后的威力，随后等待本席操作结束再传递。
                int displayPower = (frame.progress() >= 0.5f || boltPower == 0) ? checked.powerAfter() : boltPower;
                boolean displayHit = checked.hit() && frame.progress() >= 0.5f;
                lightning = Optional.of(new LightningState(LightningPhase.HELD, chair, -1,
                        indicators.clockwise(), displayPower, displayHit, 0f));
                lightningCheck = Optional.of(new LightningCheck(chair, checked.targetColor(),
                        checked.rolledColor(), checked.powerAfter(), checked.hit(), frame.progress()));
            } else if (active instanceof LightningEffect.Accepted accepted) {
                int chair = chairOf(accepted.seat());
                if (chair < 0) return false;
                int actualDraw = DrawAnimation.penaltyCount(batch.actions().get(frame.actionIndex()).events(),
                        frame.eventIndex(), stock + discard - 1);
                lightningStrike = Optional.of(new LightningStrike(
                        chair, StrikeOutcome.HAND_STRIKE, accepted.power(), actualDraw, frame.progress()));
                boltSeat = -1;
                boltPower = 0;
                boltHit = false;
            } else if (active instanceof Recycled recycled) {
                // 洗牌翻飞期间只保留可见顶牌，底叠可回收牌成叠翻回角落摸牌堆。
                discard = 1;
                recycleStack = Optional.of(new RecycleStack(recycled.count(), frame.progress()));
            } else if (active instanceof RoundEnded ended) {
                indicators = indicators.withoutPenalty();
                boltSeat = -1;
                boltPower = 0;
                boltHit = false;
                OptionalInt winnerChair = OptionalInt.empty();
                if (ended.winner().isPresent()) {
                    int chair = chairOf(ended.winner().getAsInt());
                    if (chair < 0) return false;
                    winnerChair = OptionalInt.of(chair);
                }
                roundEndEffect = Optional.of(new RoundEndEffect(winnerChair, frame.progress()));
            }
            return true;
        }

        private boolean alignTop(TabletopPlayback.Frame frame) {
            var actions = frame.batch().actions();
            var finalTop = frame.batch().after().piles();
            int size = finalTop.discardSize();
            for (int i = frame.actionIndex(); i < actions.size(); i++) {
                var events = actions.get(i).events();
                int start = i == frame.actionIndex() ? frame.eventIndex() : 0;
                for (int j = start; j < events.size(); j++) {
                    var event = events.get(j);
                    if (event instanceof Played || event instanceof CardEffect.ColorChosen) return true;
                    if (event instanceof Recycled recycled) size += recycled.count();
                    if (event instanceof Cleared clear) size -= clear.totalRemoved() - 1;
                }
            }
            top = finalTop;
            discard = size;
            return discard >= 1;
        }

        private boolean complete(List<Event> events, int index) {
            var event = events.get(index);
            if (event instanceof Drew draw) {
                penaltyRemaining = Math.max(0, penaltyRemaining - draw.count());
                stock -= draw.count();
                return stock >= 0 && change(draw.seat(), draw.count());
            }
            if (event instanceof Recycled recycled) {
                stock += recycled.count();
                // 回收后只保留顶牌，刚失效的闪电也可能被洗回。
                discard = 1;
                return true;
            }
            if (event instanceof Played play) {
                if (!change(play.seat(), -1)) return false;
                if (play.kind() == CardKind.LIGHTNING && lightningPassedAfter(events, index)) {
                    // 非收尾闪电直接放到场上，不进入弃牌堆也不替换顶牌。
                    return true;
                }
                land(play, shieldUseAfter(events, index));
            } else if (event instanceof Cleared clear) {
                // 清空牌本身已包含在前面的 Played 中。
                discard += clear.totalRemoved() - 1;
                return change(clear.seat(), 1 - clear.totalRemoved());
            } else if (event instanceof CardEffect.ColorChosen chosen && top.awaitingColor()) {
                top = new PublicPiles(stock, discard, top.kind(), top.number(), chosen.color(), false);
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
                boltSeat = checked.seat();
                boltPower = checked.powerAfter();
                boltHit = checked.hit();
            } else if (event instanceof LightningEffect.Accepted || event instanceof RoundEnded) {
                if (event instanceof RoundEnded) indicators = indicators.withoutPenalty();
                boltSeat = -1;
                boltPower = 0;
                boltHit = false;
            }
            return true;
        }

        private static boolean lightningPassedAfter(List<Event> events, int playedIndex) {
            for (int k = playedIndex + 1; k < events.size(); k++) {
                var next = events.get(k);
                if (next instanceof LightningEffect.Passed) return true;
                if (next instanceof Played) break;
            }
            return false;
        }

        private static Optional<CardEffect.ShieldUse> shieldUseAfter(List<Event> events, int playedIndex) {
            if (!(events.get(playedIndex) instanceof Played play) || play.kind() != CardKind.SHIELD) {
                return Optional.empty();
            }
            for (int k = playedIndex + 1; k < events.size(); k++) {
                var next = events.get(k);
                if (next instanceof CardEffect.Shielded shielded && shielded.seat() == play.seat()) {
                    return Optional.of(shielded.use());
                }
                if (next instanceof Played) break;
            }
            return Optional.empty();
        }

        private void land(Played play) {
            land(play, Optional.empty());
        }

        private void land(Played play, Optional<CardEffect.ShieldUse> shieldUse) {
            discard++;
            if (shieldUse.isPresent()) {
                // 挡闪电不盖顶，普通防御护盾盖顶但沿用原底色，主动护盾清空当前牌色。
                if (shieldUse.get() == CardEffect.ShieldUse.LIGHTNING) {
                    top = new PublicPiles(stock, discard, top.kind(), top.number(), top.faceColor(), top.awaitingColor());
                    return;
                }
                if (shieldUse.get() == CardEffect.ShieldUse.ORDINARY) {
                    top = new PublicPiles(stock, discard, play.kind(), play.number(), top.faceColor(), false);
                    return;
                }
            }
            boolean wild = play.kind() == CardKind.WILD || play.kind() == CardKind.WILD_DRAW_FOUR;
            top = new PublicPiles(stock, discard, play.kind(), play.number(), play.color(), wild);
        }

        private boolean draw(Drew draw, TabletopPlayback.Frame frame) {
            int index = indexOf(draw.seat());
            if (index < 0 || stock < draw.count() || draw.count() > 12) return false;
            var hand = hands.get(index);
            var transfer = DrawAnimation.sample(hand, stock, draw, frame, flights);
            stock -= transfer.launched();
            int penalty = penaltyRemaining > 0 ? penaltyTotal : draw.count() > 1 ? draw.count() : 0;
            if (penalty > 0) notice = Optional.of(new DrawNotice(hand.chairIndex(), penalty));
            return change(draw.seat(), transfer.landed());
        }

        private boolean play(Played first, TabletopPlayback.Frame frame) {
            int index = indexOf(first.seat());
            if (index < 0) return false;
            var hand = hands.get(index);
            var events = frame.events();
            if (hand.count() < events.size()) return false;
            int last = HandFan.forCount(hand.count()).size() - 1;
            for (int i = 0; i < events.size(); i++) {
                if (!(events.get(i) instanceof Played card) || card.seat() != first.seat()) return false;
                float progress = frame.playProgress(i);
                if (progress < 0) break;
                change(card.seat(), -1);
                if (progress >= 1) land(card);
                else flights.add(Flight.play(hand, Math.max(0, last - i), discard + flights.size() + 1,
                        card, progress));
            }
            return true;
        }

        private boolean clear(Played clearCard, Cleared cleared, TabletopPlayback.Frame frame) {
            if (cleared.seat() != clearCard.seat()) return false;
            int index = indexOf(clearCard.seat());
            if (index < 0) return false;
            var hand = hands.get(index);
            if (hand.count() < cleared.totalRemoved()) return false;
            var transfer = ClearAnimation.sample(hand, discard, clearCard, cleared, frame, flights);
            if (!change(clearCard.seat(), -transfer.launched())) return false;
            // 被清空的同色数字牌以牌背进入弃牌堆，不替换旧顶牌，直至清空牌最后落地盖顶。
            discard += transfer.backsLanded();
            if (transfer.clearLanded()) land(clearCard);
            clearRibbon = Optional.of(new ClearRibbon(hand.chairIndex(), clearCard.color(), frame.progress()));
            return true;
        }

        private int indexOf(int seat) {
            for (int i = 0; i < hands.size(); i++) if (hands.get(i).seat() == seat) return i;
            return -1;
        }

        private int chairOf(int seat) {
            int idx = indexOf(seat);
            return idx < 0 ? -1 : hands.get(idx).chairIndex();
        }

        private boolean change(int seat, int delta) {
            int index = indexOf(seat);
            if (index < 0) return false;
            var hand = hands.get(index);
            int count = hand.count() + delta;
            if (count < 0 || count > 122) return false;
            hands.set(index, withCount(hand, count));
            return true;
        }

        private static Hand withCount(Hand hand, int count) {
            return new Hand(hand.seat(), hand.chairIndex(), hand.operator(), count);
        }

        TabletopScene scene(Optional<ComboNotice> comboNotice, Optional<ClearNotice> clearNotice,
                            Optional<BonusNotice> bonusNotice, Optional<AnnounceNotice> announceNotice) {
            var piles = new PublicPiles(stock, discard, top.kind(), top.number(), top.faceColor(), top.awaitingColor());
            var snapshotHands = List.copyOf(hands);
            Optional<AnnounceNotice> activeAnnounce = roundEndEffect.isPresent()
                    ? Optional.empty() : filterSingleCardAnnounce(announceNotice, snapshotHands);
            return new TabletopScene(piles, snapshotHands, List.copyOf(flights),
                    Optional.empty(), notice, comboNotice, clearNotice, clearRibbon,
                    reverseEffect, skipEffect, bonusNotice, penaltyEffect, colorSpread, shieldEffect,
                    lightning, lightningCheck, lightningStrike, activeAnnounce, roundEndEffect, recycleStack, indicators);
        }
    }
}
