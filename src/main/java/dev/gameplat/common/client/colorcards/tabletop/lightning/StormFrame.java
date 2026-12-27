package dev.gameplat.common.client.colorcards.tabletop.lightning;

import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningCheck;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningPhase;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningState;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningStrike;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** 由事件进度而非本地倒计时驱动。云底、席前阴影和威力牌始终共用同一条径向轴。 */
record StormFrame(LightningStyle style, Vec3 cloud, Vec3 foot, Vec3 label, double angle,
                  double summon, double charge, double release, double disperse, double wave, boolean striking) {
    static StormFrame sample(TabletopLayout layout, @Nullable LightningState state,
                             @Nullable LightningCheck check, @Nullable LightningStrike strike,
                             boolean paused, long millis) {
        var center = layout.discard().anchor().base();
        double angle, charge, summon = 1, release = 0, disperse = 0;
        LightningStyle style;
        if (strike != null) {
            style = LightningStyle.of(strike.power());
            angle = bearing(layout, strike.chair());
            charge = 1 - smooth(.09, .46, strike.progress());
            disperse = smooth(.20, .99, strike.progress());
        } else {
            if (state == null) throw new IllegalArgumentException("Missing lightning state");
            style = state.style();
            angle = bearing(layout, state.chair());
            charge = state.hit() ? .7 : 0;
            if (state.phase() == LightningPhase.PASSING && state.targetChair() >= 0) {
                if (state.summoned()) {
                    summon = state.progress();
                    angle = bearing(layout, state.targetChair());
                } else {
                    // X 向东、Z 向南，俯视时正角顺时针。跨空椅时也沿实际方向走桌沿，不抄近路。
                    int n = state.targetChair() - state.chair();
                    int steps = state.clockwise() ? Math.floorMod(n, 4) : -Math.floorMod(-n, 4);
                    angle += steps * Math.PI / 2 * smooth(0, 1, state.progress());
                }
            } else if (check != null) {
                double t = check.progress();
                charge = smooth(0, LightningCheck.REVEAL, t);
                // 揭晓前的蓄电完全一致。揭晓后命中也只蓄势，到 Strike 才落雷。
                if (t >= LightningCheck.REVEAL && !check.hit()) {
                    charge = 1 - smooth(0, .52, check.release());
                    release = Math.sin(Math.PI * check.release());
                }
            }
        }
        double wave = paused ? 0 : Math.floorMod(millis, 3200) * Math.PI / 1600;
        var radial = ray(angle);
        double rise = (1 - smooth(.16, .94, summon)) * 1.75 + .6 * disperse;
        double hover = .032 * Math.sin(wave) - .12 * charge + .075 * release;
        Vec3 cloud = center.add(radial.scale(2)).add(0, 1.68 + rise + hover, 0);
        Vec3 foot = center.add(radial.scale(.7775)).add(0, .009, 0);
        Vec3 label = center.add(radial.scale(.625)).add(ray(angle - Math.PI / 2).scale(.36))
                .add(0, .54 + .045 * release, 0);
        // 只让真正落到席前的雷激起旋涡。满威力与转盘连发时只省略第二圈冲击波。
        boolean striking = strike != null && strike.outcome() == StrikeOutcome.HAND_STRIKE;
        return new StormFrame(style, cloud, foot, label, angle, summon, charge, release, disperse, wave, striking);
    }

    private static double bearing(TabletopLayout layout, int chair) {
        var outward = layout.hand(chair).outward();
        return Math.atan2(outward.getStepZ(), outward.getStepX());
    }

    static Vec3 ray(double angle) {
        return new Vec3(Math.cos(angle), 0, Math.sin(angle));
    }

    static double smooth(double start, double end, double value) {
        double t = Math.max(0, Math.min(1, (value - start) / (end - start)));
        return t * t * (3 - 2 * t);
    }
}
