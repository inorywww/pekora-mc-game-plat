package dev.gameplat.common.client.doudizhu.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.client.doudizhu.PokerMotion;
import dev.gameplat.common.client.doudizhu.PokerMotion.Kind;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import dev.gameplat.engine.games.doudizhu.rules.PlayKind;
import dev.gameplat.engine.games.doudizhu.rules.PlayPattern;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;

/** 一帧只从当前公开事件采样，换局、过期或被新事件覆盖时没有待播队列。 */
public record TableAnimation(@Nullable Kind kind, int seat, float time, float slide, @Nullable PlayPattern pattern,
                             List<PokerCard> gathered, Spring spring) {
    private static final TableAnimation STILL = new TableAnimation(null, -1, 1, 1, null, List.of(), Spring.NONE);
    public static final int BATCHES = 4;

    public static TableAnimation sample(Optional<PokerMotion> motion, long now) {
        var m = motion.orElse(null);
        if (m == null || !m.active(now)) return STILL;
        var pattern = m.kind() == Kind.PLAY ? PlayRules.classify(m.cards()).orElse(null) : null;
        var gathered = m.kind() == Kind.CLEAR ? m.cards().stream().sorted(PokerCard.HAND_ORDER).toList() : List.<PokerCard>of();
        return new TableAnimation(m.kind(), m.seat(), m.progress(now), ease((now - m.started()) / 200f),
                pattern, gathered, m.spring());
    }

    public boolean at(Kind event, int id) {
        return kind == event && seat == id;
    }

    static float unit(float value) {
        return Math.max(0, Math.min(1, value));
    }

    static float ease(float value) {
        float t = unit(value);
        return t * t * (3 - 2 * t);
    }

    static float arc(float value) {
        float t = unit(value);
        return 4 * t * (1 - t);
    }

    public float batch(int i) {
        return unit((time - .20f - .18f * i) / .15f);
    }

    public int arrived(int count) {
        if (kind != Kind.DEAL) return count;
        int batches = 0;
        while (batches < BATCHES && batch(batches) >= 1) batches++;
        return Math.round((float) count * batches / BATCHES);
    }

    public void shuffle(PoseStack pose, int i) {
        // 两叠错开、合拢。每层的高度固定，交叠时两组牌不会共面。
        int side = i % 2 == 0 ? -1 : 1;
        float split = arc(time / .2f);
        pose.translate(side * .16 * split, .012 * (i - 3) * split, .014 + .004 * i);
        pose.mulPose(Axis.ZP.rotationDegrees(side * (8 + i) * split));
    }

    public void deal(PoseStack pose, float progress, int chair, int layer) {
        float t = ease(progress);
        // 三路牌刚离桌心时仍有交叠，分配独立高度以免闪烁。
        pose.translate(.016f * layer, -1.08 * t, .065 + .14 * arc(t) + .012 * chair * (1 - t) + .003 * layer);
        pose.mulPose(Axis.ZP.rotationDegrees(13 * arc(t) - layer * 5));
    }

    public void bottom(PoseStack pose, int index) {
        float spread = kind == Kind.DEAL ? ease((time - .77f) / .21f) : 1;
        float flip = kind == Kind.REVEAL ? ease((time - index * .24f) / .40f) : 1;
        // 绕中轴翻转时最低角仍高于桌布。保留牌背到最后一刻，避免替换图片穿帮。
        pose.translate((index - 1) * .216f * spread, 0, .004 * index * (1 - spread) + .11 * arc(flip));
        if (flip < 1) pose.mulPose(Axis.YP.rotationDegrees(180 * (1 - flip)));
        pose.scale(1.18f, 1.18f, 1);
    }

    /** 坐标位于对应席位的平铺牌面，局部负 Y 朝持牌人，正 Z 向上。 */
    public void card(PoseStack pose, int id, PokerCard card, int index, float x, float y, float lift) {
        if (at(Kind.CLEAR, id)) {
            float stack = ease(time / .72f);
            float shrink = 1 - .99f * ease((time - .5f) * 2);
            pose.translate(x * (1 - .94 * stack), y + .11 * stack, lift + .048 * arc(time));
            pose.scale(shrink, shrink, 1);
            return;
        }
        if (!at(Kind.PLAY, id) || pattern == null) {
            pose.translate(x, y, lift);
            return;
        }
        boolean rocket = pattern.kind() == PlayKind.ROCKET;
        float jump = rocket ? arc(time / .45f) : 0;
        float fall = pattern.kind() == PlayKind.BOMB ? .15f * (1 - slide) : 0;
        float body = switch (pattern.kind()) {
            case FOUR_PAIRS, FOUR_SINGLES -> card.rank() == pattern.high() ? .064f * arc((time - .28f) / .68f) : 0;
            default -> 0;
        };
        pose.translate(x * (.74 + .26 * slide + .76 * jump), y - .25 * (1 - slide),
                lift + .045 * (1 - slide) + .32 * jump + fall + body);
        if (rocket) pose.mulPose(Axis.ZP.rotationDegrees((index == 0 ? 1 : -1) * 19 * jump));
    }

    public void crown(PoseStack pose, int previousChair, int chair) {
        boolean moving = kind == Kind.LANDLORD || kind == Kind.BID && previousChair != chair;
        float t = moving ? ease(time / .70f) : 1;
        int delta = Math.floorMod(chair - previousChair + 2, 4) - 2;
        // 绕桌心沿最短弧移动。首次叫地主时由桌心升起。
        if (previousChair >= 0) pose.mulPose(Axis.ZP.rotationDegrees(delta * 90 * (1 - t)));
        float travel = previousChair < 0 ? t : 1;
        pose.translate(0, -.68f * travel, .018 + .23 * arc(t));
        float scale = 1 + .30f * arc(t);
        pose.scale(scale, scale, 1);
    }

    public static float pop(float t) {
        return (.55f + .45f * ease(t / .16f) + .18f * arc((t - .10f) / .36f))
                * (1 - .96f * ease((t - .82f) / .18f));
    }
}
