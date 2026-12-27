package dev.gameplat.common.client.colorcards.tabletop.penalty;

import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect.BREAK;
import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect.IMPACT;

/** 每拍只按公开进度采样。压拍末帧与反弹首帧共享形变，缩短播放队列时无需重排关键帧。 */
record BundlePose(Vec3 center, float yaw, float size, float squash, float spread,
                  float bind, float tremor, float split, float flip, float alpha, float labelLift, float sheen) {
    static Vec3 seat(TabletopLayout layout, int chair) {
        // 靠席位左前方，避开右侧闪电、中央顶牌和手牌扇面。给近席 MAX 扣下方的反制按钮留空。
        // 角位向桌内多收半张牌，避免高倍率断带的冲击环扫出相邻桌边。
        var hand = layout.hand(chair);
        return hand.diagonal() ? hand.offset(-.21, .49, .477) : hand.offset(-.405, .336, .477);
    }

    static BundlePose steady(TabletopLayout layout, int chair, float bob, float opacity) {
        return new BundlePose(seat(layout, chair).add(0, bob, 0), yaw(layout, chair), 1, 0, 0, 1, 0, 0, 1, opacity, 0, 0);
    }

    static BundlePose sample(TabletopLayout layout, PenaltyEffect effect, float time) {
        float p = clamp(time);
        int src = effect.sourceChair();
        int dst = effect.targetChair() < 0 ? src : effect.targetChair();
        var from = seat(layout, src);
        var to = seat(layout, dst);
        float move = 0, lift = 0, squeeze = 0, open = 0, bind = 1, labelLift = 0;
        float size = 1, shake = 0, split = 0, flip = 1, alpha = 1, sheen = 0;
        switch (effect.motion()) {
            case LAUNCH -> {
                from = layout.discard().anchor().offset(0, 0, .23);
                move = smooth((p - .16f) / .84f);
                open = pulse(p / .49f);
                bind = smooth((p - .18f) / .21f);
                sheen = clamp((p - .32f) / .48f);
                size = smooth(p / .21f) + .1f * open;
                lift = .090f * open + .092f * pulse(move);
            }
            case STACK -> {
                float hit = 1 - smooth(Math.abs(p - IMPACT) / .14f);
                float after = clamp((p - IMPACT) / (1 - IMPACT));
                squeeze = .70f * hit;
                flip = 1 - .78f * hit;
                // 撞击前保留整齐的旧牌摞。新牌插入后先错开，再随束带合拢，末段只保留滑行。
                open = .34f * pulse(after / .46f);
                bind = 1 - .30f * pulse(after / .54f);
                sheen = clamp(after / .78f);
                move = smooth(after);
                size += .115f * pulse(after / .56f);
                lift = .085f * pulse(move);
                if (effect.amount() >= 8) shake = (float) Math.sin(after * Math.PI * 5) * (1 - after);
            }
            case PRESS -> {
                labelLift = smooth(p / .62f);
                squeeze = smooth((p - .32f) / .46f);
            }
            case REFLECT -> {
                // 牌摞一弹出就自行升高，数字比拍面更早归位，避免重复抬高。
                labelLift = 1 - smooth(p / .18f);
                squeeze = 1 - smooth(p / .23f);
                move = 1 - (1 - p) * (1 - p);
                lift = .096f * pulse(move);
                size += .10f * pulse(p / .38f);
            }
            case PASS -> {
                squeeze = .76f * (1 - smooth(Math.abs(p - IMPACT) / .16f));
                move = smooth((p - IMPACT) / (1 - IMPACT));
                lift = .105f * pulse(move);
            }
            case SNAP -> {
                float after = clamp((p - BREAK) / (1 - BREAK));
                // 断裂声所在的这一帧就要看得见缺口，不能再多保留一帧完整的带子。
                split = p < BREAK ? 0 : .045f + .955f * after;
                open = smooth(after / .80f);
                squeeze = .60f * (1 - smooth(Math.abs(p - BREAK) / BREAK));
                size = 1 - .78f * smooth((after - .16f) / .84f);
                alpha = 1 - smooth((after - .17f) / .81f);
                lift = .065f * pulse(after) - .05f * after;
            }
        }
        Vec3 at = from.lerp(to, move).add(0, lift - .046 * squeeze, 0);
        if (effect.motion() == PenaltyMotion.PRESS || effect.motion() == PenaltyMotion.REFLECT) {
            // 蓄力时紧贴向后弯的拍面，弹出时才离拍，避免压缩时悬空。
            at = at.subtract(to.subtract(from).normalize().scale(.074 * squeeze));
        }
        if (effect.motion() == PenaltyMotion.PASS) {
            // 跳板沿桌外侧挑起，不穿过中央弃牌堆。两人隔桌时仍有清晰侧向弧度。
            var delta = to.subtract(from);
            var side = new Vec3(-delta.z, 0, delta.x).normalize();
            if (side.dot(from.subtract(layout.discard().anchor().base())) < -1e-5) side = side.scale(-1);
            at = at.add(side.scale(.24 * pulse(move)));
        }
        float first = yaw(layout, src);
        float turn = (float) Math.IEEEremainder(yaw(layout, dst) - first, 360);
        return new BundlePose(at, first + turn * move, size, squeeze, open, bind, shake, split, flip, alpha, labelLift, sheen);
    }

    private static float yaw(TabletopLayout layout, int chair) {
        return -layout.hand(chair).yaw();
    }

    static float smooth(float value) {
        float t = clamp(value);
        return t * t * (3 - 2 * t);
    }

    static float pulse(float value) {
        return value <= 0 || value >= 1 ? 0 : (float) Math.sin(Math.PI * value);
    }

    static float clamp(float value) {
        return Math.max(0, Math.min(1, value));
    }
}
